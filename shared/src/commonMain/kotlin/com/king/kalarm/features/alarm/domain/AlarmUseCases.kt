package com.king.kalarm.features.alarm.domain

import com.king.kalarm.core.TimeProvider
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first

/*
 * Mỗi use case là MỘT việc người dùng (hoặc hệ thống) muốn làm.
 *
 * `operator fun invoke` cho phép gọi đối tượng như gọi hàm: saveAlarm(...) thay vì
 * saveAlarm.invoke(...).
 *
 * Các lớp này được đặt chung một file vì chúng ngắn và cùng chủ đề; Kotlin không bắt
 * mỗi lớp một file như Java.
 */

val SNOOZE_DURATION = 5.minutes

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

class DeleteAlarm(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
) {
    suspend operator fun invoke(id: Long) {
        scheduler.cancel(id)
        repository.delete(id)
    }
}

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
