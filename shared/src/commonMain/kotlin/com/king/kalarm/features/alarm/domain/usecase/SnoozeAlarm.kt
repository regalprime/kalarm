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
