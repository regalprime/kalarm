package com.king.kalarm.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import com.king.kalarm.CHANNEL_ALARM
import com.king.kalarm.NOTIFICATION_ALARM
import com.king.kalarm.PENDING_INTENT_FLAGS
import com.king.kalarm.R
import com.king.kalarm.features.alarm.domain.usecase.HandleAlarmFired
import com.king.kalarm.features.alarm.domain.usecase.SnoozeAlarm
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Phát chuông và rung cho tới khi người dùng tắt.
 *
 * Foreground service: chạy không cần màn hình, đổi lại phải luôn hiện một thông báo.
 *
 * shortcut: hai báo thức reo chồng nhau dùng chung một chuông, "Báo lại" chỉ áp dụng cho
 * cái sau cùng. Nâng cấp thành hàng đợi nếu cần.
 */
class AlarmRingService : Service() {
    private val handleAlarmFired: HandleAlarmFired by inject()
    private val snoozeAlarm: SnoozeAlarm by inject()
    private val ringing: RingingState by inject()
    private val appScope: CoroutineScope by inject()

    private val scope = MainScope() // coroutine chạy trên luồng chính, hủy ở onDestroy
    private var player: MediaPlayer? = null
    private val vibrator by lazy { getSystemService<Vibrator>() }
    private val wakeLock by lazy {
        getSystemService<PowerManager>()?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kalarm:ringing")
    }

    override fun onBind(intent: Intent?) = null // không cho nơi khác "gắn" vào service

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RING -> ring(intent.getLongExtra(EXTRA_ALARM_ID, 0))
            ACTION_SNOOZE -> {
                // appScope chứ không phải scope: stopSelf hủy scope trước khi kịp lưu.
                ringing.alarm.value?.let { alarm -> appScope.launch { snoozeAlarm(alarm.id) } }
                stopSelf()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun ring(id: Long) {
        // Phải gọi startForeground trong vài giây, nên gọi ngay, trước khi đọc database.
        showNotification(label = ringing.alarm.value?.label.orEmpty())
        // Giữ CPU thức trong lúc chuẩn bị; sau đó MediaPlayer tự giữ.
        wakeLock?.acquire(1.minutes.inWholeMilliseconds)

        scope.launch {
            val alarm = handleAlarmFired(id)
            if (alarm != null) {
                ringing.alarm.value = alarm
                showNotification(alarm.label)
                startSoundAndVibration()
            } else if (ringing.alarm.value == null) {
                stopSelf() // báo thức vừa bị xóa hoặc tắt
            }
        }
    }

    @Suppress("DEPRECATION") // bản thay thế của vibrate(...) chỉ có từ Android 13
    private fun startSoundAndVibration() {
        if (player != null) return // đang kêu rồi
        player = createPlayer()
        val pattern = longArrayOf(0, 800, 600) // chờ, rung, nghỉ (mili giây)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0), alarmAudio)
        } else {
            vibrator?.vibrate(pattern, 0, alarmAudio)
        }
    }

    private fun createPlayer(): MediaPlayer? {
        val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val newPlayer = MediaPlayer()
        return try {
            newPlayer.apply {
                // USAGE_ALARM: dùng âm lượng báo thức, vẫn kêu khi máy ở chế độ im lặng.
                setAudioAttributes(alarmAudio)
                setWakeMode(this@AlarmRingService, PowerManager.PARTIAL_WAKE_LOCK)
                setDataSource(this@AlarmRingService, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            // File nhạc chuông hỏng hay bị xóa: vẫn còn rung và màn hình, đừng crash.
            Log.e("AlarmRingService", "Không phát được nhạc chuông", e)
            newPlayer.release()
            null
        }
    }

    private fun showNotification(label: String) {
        val fullScreen = PendingIntent.getActivity(
            this, 0, Intent(this, RingingActivity::class.java), PENDING_INTENT_FLAGS,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(getString(R.string.alarm_ringing))
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setContentIntent(fullScreen)
            // Máy đang khóa: mở toàn màn hình. Đang dùng máy: chỉ hiện thông báo nổi.
            .setFullScreenIntent(fullScreen, true)
            .addAction(0, getString(R.string.dismiss), actionIntent(ACTION_DISMISS))
            .addAction(0, getString(R.string.snooze), actionIntent(ACTION_SNOOZE))
            .build()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ALARM, notification, type)
    }

    private fun actionIntent(action: String): PendingIntent =
        PendingIntent.getService(this, 0, serviceIntent(this, action), PENDING_INTENT_FLAGS)

    override fun onDestroy() {
        ringing.alarm.value = null // RingingActivity thấy null sẽ tự đóng
        player?.release()
        vibrator?.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_RING = "ring"
        const val ACTION_DISMISS = "dismiss"
        const val ACTION_SNOOZE = "snooze"

        private val alarmAudio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        fun serviceIntent(context: Context, action: String): Intent =
            Intent(context, AlarmRingService::class.java).setAction(action)

        fun ringIntent(context: Context, alarmId: Long): Intent =
            serviceIntent(context, ACTION_RING).putExtra(EXTRA_ALARM_ID, alarmId)
    }
}
