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
