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
