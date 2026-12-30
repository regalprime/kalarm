# Bài 5: Báo thức trên Android

## Vì sao không dùng `delay(8.hours)`?

Android đóng app chạy nền để tiết kiệm pin, và CPU ngủ khi tắt màn hình. Phải nhờ hệ điều hành đánh thức
bằng **AlarmManager**.

## Chuỗi sự kiện

```
AlarmManager ─► AlarmReceiver ─► AlarmRingService ─► thông báo ─► RingingActivity
 (đúng giờ)      (vài giây)       (chuông, rung)                  (nút Tắt / Báo lại)
```

| Thành phần | Vai trò | Vì sao cần |
|---|---|---|
| [AndroidAlarmScheduler](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/AndroidAlarmScheduler.kt) | Đặt/hủy lịch | `setAlarmClock` reo đúng giờ kể cả khi máy ngủ sâu |
| [AlarmReceiver](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/AlarmReceiver.kt) | Nhận tín hiệu | Hệ thống gọi được cả khi app đã đóng |
| [AlarmRingService](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/AlarmRingService.kt) | Phát chuông | Receiver chỉ sống vài giây; foreground service sống lâu |
| [RingingActivity](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/RingingActivity.kt) | Màn hình tắt chuông | Hiện đè lên màn hình khóa |
| [RescheduleReceiver](../../androidApp/src/main/kotlin/com/king/kalarm/RescheduleReceiver.kt) | Đặt lại lịch | Android **xóa hết** lịch khi khởi động lại máy |

Mọi thành phần và quyền đều phải khai báo trong
[AndroidManifest.xml](../../androidApp/src/main/AndroidManifest.xml).

## Hai kiểu hẹn giờ

Cả "sau 20 phút" và "lúc 6:30" cuối cùng đều thành **một thời điểm** (`Instant`). Hàm `nextTrigger` trong
[Alarm.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/model/Alarm.kt) lo việc đó; phần Android
chỉ biết "reo lúc này". Phân biệt ba kiểu thời gian:

- `Instant`: một thời điểm tuyệt đối, giống nhau trên toàn thế giới.
- `LocalTime`: "6:30", chưa biết ngày nào, ở đâu.
- `Duration`: một khoảng, "20 phút".

## Các quyết định đáng chú ý

1. **Đặt lịch lần sau ngay khi vừa reo**, không đợi bấm "Tắt". Nếu app bị đóng khi đang reo, báo thức ngày mai vẫn còn.
2. **Gọi `startForeground` trước, đọc database sau.** Android bắt gọi trong vài giây, trễ là crash.
3. **Phát nhạc lỗi thì vẫn rung.** Với app báo thức, im lặng là lỗi tệ nhất.

## Giới hạn cần biết

- Người dùng bấm **Buộc dừng** (Force stop) trong Cài đặt: Android xóa lịch cho tới khi mở lại app. App nào cũng vậy.
- Sau khi khởi động lại máy, lịch được khôi phục **sau lần mở khóa đầu tiên**. Muốn sớm hơn phải dùng Direct Boot.
- Một số máy (Xiaomi, Oppo, Vivo, Huawei...) tự tắt app nền rất mạnh; hãy cho app chạy tự động trong cài đặt pin.
- Âm lượng **báo thức** bằng 0 thì không có tiếng. Đây là thanh âm lượng riêng, khác với nhạc.

## Vì sao iOS chưa có?

iOS không cho app tự phát chuông theo cách trên. Báo thức thật cần AlarmKit (iOS 26 trở lên), viết bằng Swift.
Trong [IosModule.kt](../../shared/src/iosMain/kotlin/com/king/kalarm/di/IosModule.kt), `UnsupportedAlarmScheduler` giữ chỗ;
sau này chỉ cần thay lớp đó.

Trước: [Bài 4](04-compose.md) · Tiếp theo: [Bài 6: Pomodoro](06-pomodoro-va-luu-tru.md)

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `androidApp/src/main/AndroidManifest.xml`

Đường dẫn: `androidApp/src/main/AndroidManifest.xml`

- **What (là gì):** Bản khai báo quyền và thành phần.
- **When (khi nào):** Hệ thống đọc lúc cài app.
- **Where (ở đâu):** Module app.
- **Why (vì sao):** Thành phần không khai báo thì hệ thống không gọi được.
- **How (làm thế nào):** `exported="false"` cho mọi thứ không cần app khác gọi.

```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Bản khai báo của app với hệ điều hành: cần quyền gì, có những thành phần nào. -->
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <!-- Hẹn giờ chính xác. Android 13+ cấp sẵn USE_EXACT_ALARM cho app báo thức;
         Android 12 dùng SCHEDULE_EXACT_ALARM và người dùng có thể thu hồi. -->
    <uses-permission android:name="android.permission.USE_EXACT_ALARM" />
    <uses-permission
        android:name="android.permission.SCHEDULE_EXACT_ALARM"
        android:maxSdkVersion="32" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <!-- Hiện màn hình báo thức đè lên màn hình khóa. -->
    <uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />

    <application
        android:name=".KalarmApplication"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.Light.NoActionBar">
        <activity
            android:exported="true"
            android:name=".MainActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />

                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <!-- exported="false": app khác không gọi được. -->
        <activity
            android:name=".alarm.RingingActivity"
            android:excludeFromRecents="true"
            android:exported="false"
            android:launchMode="singleInstance"
            android:taskAffinity="" />

        <service
            android:name=".alarm.AlarmRingService"
            android:exported="false"
            android:foregroundServiceType="systemExempted" />

        <receiver
            android:name=".alarm.AlarmReceiver"
            android:exported="false" />
        <receiver
            android:name=".pomodoro.PomodoroReceiver"
            android:exported="false" />

        <!-- Lịch hẹn mất khi khởi động lại máy hoặc cập nhật app, nên cần đặt lại. -->
        <receiver
            android:name=".RescheduleReceiver"
            android:exported="false">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
                <action android:name="android.intent.action.TIMEZONE_CHANGED" />
                <action android:name="android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" />
            </intent-filter>
        </receiver>
    </application>

</manifest>
```

### `alarm/AndroidAlarmScheduler.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/alarm/AndroidAlarmScheduler.kt`

- **What (là gì):** Cài đặt `AlarmScheduler` bằng `AlarmManager`.
- **When (khi nào):** Lưu, bật, báo lại, khởi động lại máy.
- **Where (ở đâu):** `androidApp`, đăng ký trong `KalarmApplication`.
- **Why (vì sao):** `setAlarmClock` reo đúng giờ kể cả khi máy ngủ sâu.
- **How (làm thế nào):** `requestCode` = id báo thức nên mỗi báo thức một lịch.

```kotlin
package com.king.kalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.king.kalarm.PENDING_INTENT_FLAGS
import com.king.kalarm.canUseExactAlarms
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.openAppIntent

const val EXTRA_ALARM_ID = "alarm_id"

/** Hiện thực AlarmScheduler bằng AlarmManager của Android. */
class AndroidAlarmScheduler(private val context: Context) : AlarmScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override val isSupported = true

    override fun schedule(alarm: Alarm) {
        val triggerAt = requireNotNull(alarm.triggerAt) { "Báo thức đang tắt thì không đặt lịch" }
        // Thiếu quyền thì bỏ qua; RescheduleReceiver sẽ đặt lại ngay khi người dùng cấp quyền.
        if (!alarmManager.canUseExactAlarms()) return
        // setAlarmClock là loại lịch mạnh nhất: reo đúng giờ kể cả khi máy ngủ sâu (Doze),
        // và hiện biểu tượng báo thức trên thanh trạng thái.
        alarmManager.setAlarmClock(
            AlarmManager.AlarmClockInfo(triggerAt.toEpochMilliseconds(), openAppIntent(context)),
            pendingIntent(alarm.id),
        )
    }

    override fun cancel(id: Long) = alarmManager.cancel(pendingIntent(id))

    // Hệ thống phân biệt các lịch bằng requestCode, nên dùng id báo thức làm requestCode.
    private fun pendingIntent(id: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        id.toInt(),
        Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_ALARM_ID, id),
        PENDING_INTENT_FLAGS,
    )
}
```

### `alarm/AlarmReceiver.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/alarm/AlarmReceiver.kt`

- **What (là gì):** Điểm hệ thống gọi khi đến giờ.
- **When (khi nào):** Đúng giờ hẹn, kể cả app đã đóng.
- **Where (ở đâu):** Khai báo trong Manifest.
- **Why (vì sao):** Receiver sống vài giây, không đủ để phát chuông.
- **How (làm thế nào):** Chuyển id cho foreground service.

```kotlin
package com.king.kalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * Hệ thống gọi vào đây đúng giờ hẹn, kể cả khi app đã đóng.
 *
 * Receiver chỉ sống vài giây nên không tự phát chuông được; nó giao việc cho Service.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ALARM_ID, 0)
        ContextCompat.startForegroundService(context, AlarmRingService.ringIntent(context, id))
    }
}
```

### `alarm/AlarmRingService.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/alarm/AlarmRingService.kt`

- **What (là gì):** Service phát chuông, rung và hiện thông báo.
- **When (khi nào):** Từ lúc đến giờ tới khi tắt hoặc báo lại.
- **Where (ở đâu):** `androidApp`.
- **Why (vì sao):** Foreground service là cách được phép chạy lâu.
- **How (làm thế nào):** Gọi `startForeground` ngay, sau đó mới đọc database; giữ wake lock ngắn; phát âm thanh kênh báo thức.

```kotlin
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
```

### `alarm/RingingState.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/alarm/RingingState.kt`

- **What (là gì):** Trạng thái "báo thức nào đang reo".
- **When (khi nào):** Service ghi khi reo, xóa khi dừng.
- **Where (ở đâu):** Singleton trong Koin.
- **Why (vì sao):** Service và Activity cần chung một nguồn sự thật.
- **How (làm thế nào):** `MutableStateFlow<Alarm?>`.

```kotlin
package com.king.kalarm.alarm

import com.king.kalarm.features.alarm.domain.model.Alarm
import kotlinx.coroutines.flow.MutableStateFlow

/** Báo thức đang reo, null nếu không có. Service ghi, Activity đọc. */
class RingingState {
    val alarm = MutableStateFlow<Alarm?>(null)
}
```

### `alarm/RingingActivity.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/alarm/RingingActivity.kt`

- **What (là gì):** Màn hình tắt chuông trên màn hình khóa.
- **When (khi nào):** Thông báo toàn màn hình mở nó.
- **Where (ở đâu):** `androidApp`.
- **Why (vì sao):** Người dùng tắt được mà không cần mở khóa.
- **How (làm thế nào):** Quan sát `RingingState`, null thì `finish()`; gửi lệnh về service.

```kotlin
package com.king.kalarm.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.features.alarm.ui.RingingScreen
import org.koin.android.ext.android.inject

/** Màn hình báo thức, hiện được trên màn hình khóa. */
class RingingActivity : ComponentActivity() {
    private val ringing: RingingState by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        setContent {
            val alarm by ringing.alarm.collectAsStateWithLifecycle()
            // Service đã dừng (tắt từ thông báo chẳng hạn) thì đóng màn hình.
            LaunchedEffect(alarm) { if (alarm == null) finish() }
            alarm?.let {
                RingingScreen(
                    label = it.label,
                    onDismiss = { send(AlarmRingService.ACTION_DISMISS) },
                    onSnooze = { send(AlarmRingService.ACTION_SNOOZE) },
                )
            }
        }
    }

    private fun send(action: String) {
        startService(AlarmRingService.serviceIntent(this, action))
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
```

### `features/alarm/domain/usecase/HandleAlarmFired.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/HandleAlarmFired.kt`

- **What (là gì):** Xử lý lúc báo thức bắt đầu reo.
- **When (khi nào):** Service vừa nhận id.
- **Where (ở đâu):** Domain.
- **Why (vì sao):** Đặt lịch lần sau ngay, phòng app bị đóng khi đang reo.
- **How (làm thế nào):** Lặp thì tính giờ kế tiếp; một lần thì tắt.

```kotlin
package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.isRepeating
import com.king.kalarm.features.alarm.domain.model.nextTrigger
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler

/**
 * Gọi khi báo thức bắt đầu reo. Trả về báo thức cần reo, hoặc null nếu nó đã bị tắt/xóa.
 *
 * Lần reo kế tiếp được đặt NGAY lúc này chứ không đợi người dùng bấm "Tắt": nếu app bị
 * hệ thống đóng khi đang reo, báo thức lặp của ngày mai vẫn còn.
 */
class HandleAlarmFired(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(id: Long): Alarm? {
        // `?:` (Elvis): nếu vế trái null thì chạy vế phải, ở đây là thoát hàm.
        val alarm = repository.get(id) ?: return null
        if (!alarm.isEnabled) return null

        val next = if (alarm.schedule.isRepeating) {
            alarm.schedule.nextTrigger(time.now(), time.zone())
        } else {
            null
        }
        val updated = alarm.copy(triggerAt = next)
        repository.save(updated)
        if (next != null) scheduler.schedule(updated)
        return alarm
    }
}
```

### `features/alarm/domain/usecase/SnoozeAlarm.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/SnoozeAlarm.kt`

- **What (là gì):** Báo lại sau 5 phút.
- **When (khi nào):** Người dùng bấm Báo lại.
- **Where (ở đâu):** Domain.
- **Why (vì sao):** Thời lượng là quy tắc nghiệp vụ nên ở domain.
- **How (làm thế nào):** Đặt `triggerAt = now + SNOOZE_DURATION` rồi đặt lịch.

```kotlin
package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import kotlin.time.Duration.Companion.minutes

/*
 * Mỗi use case là MỘT việc người dùng (hoặc hệ thống) muốn làm.
 *
 * `operator fun invoke` cho phép gọi đối tượng như gọi hàm: saveAlarm(...) thay vì
 * saveAlarm.invoke(...).
 */

val SNOOZE_DURATION = 5.minutes

/** Báo lại sau 5 phút. Với báo thức lặp, lịch ngày sau được tính lại khi nó reo lần nữa. */
class SnoozeAlarm(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(id: Long) {
        val alarm = repository.get(id) ?: return
        val snoozed = alarm.copy(triggerAt = time.now() + SNOOZE_DURATION)
        repository.save(snoozed)
        scheduler.schedule(snoozed)
    }
}
```

### `features/alarm/domain/usecase/RescheduleAlarms.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/RescheduleAlarms.kt`

- **What (là gì):** Đặt lại toàn bộ lịch.
- **When (khi nào):** Sau khởi động lại, cập nhật app, đổi múi giờ, được cấp quyền.
- **Where (ở đâu):** Domain; `RescheduleReceiver` gọi.
- **Why (vì sao):** Android xóa lịch khi tắt máy.
- **How (làm thế nào):** Báo thức một lần đã lỡ thì tắt; lặp thì tính lại.

```kotlin
package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import com.king.kalarm.features.alarm.domain.model.isRepeating
import com.king.kalarm.features.alarm.domain.model.nextTrigger
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import kotlinx.coroutines.flow.first

/**
 * Đặt lại toàn bộ lịch. Android xóa sạch lịch hẹn khi máy khởi động lại.
 *
 * Báo thức một lần đã lỡ trong lúc máy tắt sẽ chuyển sang trạng thái tắt.
 */
class RescheduleAlarms(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
) {
    /** @param zoneChanged true khi đổi múi giờ: "7 giờ sáng" giờ ứng với một thời điểm khác. */
    suspend operator fun invoke(zoneChanged: Boolean = false) {
        val now = time.now()
        for (alarm in repository.observeAll().first()) {
            val triggerAt = alarm.triggerAt ?: continue
            val missed = triggerAt <= now
            val next = when {
                missed && !alarm.schedule.isRepeating -> null
                missed || (zoneChanged && alarm.schedule is AlarmSchedule.At) ->
                    alarm.schedule.nextTrigger(now, time.zone())
                else -> triggerAt
            }
            val updated = alarm.copy(triggerAt = next)
            if (updated != alarm) repository.save(updated)
            if (next != null) scheduler.schedule(updated)
        }
    }
}
```

### `RescheduleReceiver.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/RescheduleReceiver.kt`

- **What (là gì):** Receiver nghe sự kiện hệ thống.
- **When (khi nào):** Xem các action trong Manifest.
- **Where (ở đâu):** `androidApp`.
- **Why (vì sao):** Không có nó thì mất báo thức sau khi khởi động lại.
- **How (làm thế nào):** Lấy phụ thuộc bằng `get()` vì Android tự tạo Receiver.

```kotlin
package com.king.kalarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.king.kalarm.features.alarm.domain.usecase.RescheduleAlarms
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import kotlinx.coroutines.CoroutineScope
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * Đặt lại mọi lịch hẹn sau khi khởi động lại máy, cập nhật app hoặc đổi múi giờ.
 *
 * Android tự tạo Receiver nên không truyền phụ thuộc qua constructor được;
 * KoinComponent cho phép lấy chúng bằng get().
 */
class RescheduleReceiver : BroadcastReceiver(), KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        launchAsync(get<CoroutineScope>()) {
            get<RescheduleAlarms>()(zoneChanged = intent.action == Intent.ACTION_TIMEZONE_CHANGED)
            get<PomodoroController>().restore()
        }
    }
}
```

### `ExactAlarms.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/ExactAlarms.kt`

- **What (là gì):** Kiểm tra quyền báo thức chính xác.
- **When (khi nào):** Trước khi đặt lịch.
- **Where (ở đâu):** `androidApp`.
- **Why (vì sao):** Android 12+ người dùng có thể thu hồi quyền.
- **How (làm thế nào):** Bản cũ coi như luôn có quyền.

```kotlin
package com.king.kalarm

import android.app.AlarmManager
import android.os.Build

/** Chỉ Android 12 (API 31, 32) cho người dùng thu hồi quyền này đối với app của ta. */
fun AlarmManager.canUseExactAlarms(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()
```

### `Notifications.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/Notifications.kt`

- **What (là gì):** Kênh thông báo và PendingIntent dùng chung.
- **When (khi nào):** Tạo kênh lúc app khởi động.
- **Where (ở đâu):** `androidApp`.
- **Why (vì sao):** Android 8+ bắt buộc có kênh.
- **How (làm thế nào):** `IMMUTABLE` để nơi khác không sửa được intent.

```kotlin
package com.king.kalarm

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat

const val CHANNEL_ALARM = "alarm"
const val CHANNEL_TIMER = "pomodoro_timer"
const val CHANNEL_FINISHED = "pomodoro_finished"

const val NOTIFICATION_ALARM = 1
const val NOTIFICATION_TIMER = 2
const val NOTIFICATION_FINISHED = 3

/** Từ Android 8, mỗi thông báo phải thuộc một kênh để người dùng bật/tắt riêng từng loại. */
fun createNotificationChannels(context: Context) {
    fun channel(id: String, name: Int, importance: Int, silent: Boolean) =
        NotificationChannelCompat.Builder(id, importance)
            .setName(context.getString(name))
            .apply { if (silent) setSound(null, null) }
            .build()

    NotificationManagerCompat.from(context).createNotificationChannelsCompat(
        listOf(
            // Im lặng vì AlarmRingService tự phát chuông.
            channel(CHANNEL_ALARM, R.string.channel_alarm, NotificationManagerCompat.IMPORTANCE_HIGH, silent = true),
            channel(CHANNEL_TIMER, R.string.channel_timer, NotificationManagerCompat.IMPORTANCE_LOW, silent = true),
            channel(CHANNEL_FINISHED, R.string.channel_finished, NotificationManagerCompat.IMPORTANCE_HIGH, silent = false),
        ),
    )
}

/**
 * PendingIntent là "phiếu ủy quyền": giao cho hệ thống để nó thực hiện việc này thay app.
 * IMMUTABLE: người giữ phiếu không sửa được nội dung.
 */
const val PENDING_INTENT_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
    context, 0, Intent(context, MainActivity::class.java), PENDING_INTENT_FLAGS,
)
```

## Nâng lên chuẩn enterprise

**Còn thiếu để đạt mức sản phẩm** (chưa có code trong dự án): Direct Boot để reo trước lần mở khóa đầu tiên; hàng đợi khi hai báo thức reo chồng nhau; ghi log sự cố (Crashlytics hoặc Sentry); thử trên máy của nhiều hãng vì chế độ tiết kiệm pin.
