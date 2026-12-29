package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import com.king.kalarm.features.alarm.domain.model.nextTrigger
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler

/** Tạo mới hoặc sửa báo thức, rồi bật nó lên. */
class SaveAlarm(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(id: Long, label: String, schedule: AlarmSchedule) {
        val alarm = Alarm(
            id = id,
            label = label.trim(),
            schedule = schedule,
            triggerAt = schedule.nextTrigger(time.now(), time.zone()),
        )
        // Phải lưu trước để có id, vì id là "tên" của lịch hẹn trong hệ điều hành.
        val savedId = repository.save(alarm)
        scheduler.schedule(alarm.copy(id = savedId))
    }
}
