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
