package com.king.kalarm.pomodoro

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.king.kalarm.CHANNEL_FINISHED
import com.king.kalarm.CHANNEL_TIMER
import com.king.kalarm.NOTIFICATION_FINISHED
import com.king.kalarm.NOTIFICATION_TIMER
import com.king.kalarm.PENDING_INTENT_FLAGS
import com.king.kalarm.R
import com.king.kalarm.canUseExactAlarms
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import com.king.kalarm.openAppIntent

/**
 * Không cần service chạy nền để đếm giờ: AlarmManager gọi dậy lúc hết giờ, còn đồng hồ
 * đếm lùi trên thông báo do hệ thống tự vẽ. Đỡ tốn pin và không sợ app bị đóng.
 */
class AndroidPomodoroReminder(private val context: Context) : PomodoroReminder {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val notifications = NotificationManagerCompat.from(context)

    private val finishIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, PomodoroReceiver::class.java), PENDING_INTENT_FLAGS,
    )

    override fun update(state: PomodoroState) {
        val timer = state.timer
        if (timer !is TimerStatus.Running) {
            alarmManager.cancel(finishIntent)
            notifications.cancel(NOTIFICATION_TIMER)
            return
        }

        val endsAt = timer.endsAt.toEpochMilliseconds()
        if (alarmManager.canUseExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, finishIntent)
        } else {
            // Khác báo thức: Pomodoro trễ vài phút vẫn chấp nhận được.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, finishIntent)
        }
        notifications.cancel(NOTIFICATION_FINISHED)
        show(
            NOTIFICATION_TIMER,
            builder(CHANNEL_TIMER)
                .setContentTitle(state.phase.title())
                .setOngoing(true)
                .setWhen(endsAt)
                .setUsesChronometer(true)
                .setChronometerCountDown(true),
        )
    }

    override fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase) = show(
        NOTIFICATION_FINISHED,
        builder(CHANNEL_FINISHED)
            .setContentTitle(context.getString(R.string.finished_title, finished.title()))
            .setContentText(context.getString(R.string.finished_next, next.title()))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true),
    )

    private fun builder(channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_timer)
        .setContentIntent(openAppIntent(context))

    @SuppressLint("MissingPermission") // đã kiểm tra bằng areNotificationsEnabled
    private fun show(id: Int, builder: NotificationCompat.Builder) {
        if (notifications.areNotificationsEnabled()) notifications.notify(id, builder.build())
    }

    private fun PomodoroPhase.title(): String = context.getString(
        when (this) {
            PomodoroPhase.Focus -> R.string.phase_focus
            PomodoroPhase.ShortBreak -> R.string.phase_short_break
            PomodoroPhase.LongBreak -> R.string.phase_long_break
        },
    )
}
