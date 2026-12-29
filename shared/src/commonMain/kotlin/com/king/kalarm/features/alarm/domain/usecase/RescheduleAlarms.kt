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
