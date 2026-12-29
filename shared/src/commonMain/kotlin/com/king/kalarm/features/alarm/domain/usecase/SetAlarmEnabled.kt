package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.nextTrigger
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler

class SetAlarmEnabled(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(alarm: Alarm, enabled: Boolean) {
        // if/else trong Kotlin là biểu thức, trả về được giá trị.
        val triggerAt = if (enabled) alarm.schedule.nextTrigger(time.now(), time.zone()) else null
        val updated = alarm.copy(triggerAt = triggerAt)
        repository.save(updated)
        if (enabled) scheduler.schedule(updated) else scheduler.cancel(alarm.id)
    }
}
