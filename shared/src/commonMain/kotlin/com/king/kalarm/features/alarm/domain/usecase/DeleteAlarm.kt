package com.king.kalarm.features.alarm.domain.usecase

import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler

class DeleteAlarm(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
) {
    suspend operator fun invoke(id: Long) {
        scheduler.cancel(id)
        repository.delete(id)
    }
}
