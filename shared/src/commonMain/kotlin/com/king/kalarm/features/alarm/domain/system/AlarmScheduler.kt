package com.king.kalarm.features.alarm.domain.system

import com.king.kalarm.features.alarm.domain.model.Alarm

/** Nhờ hệ điều hành đánh thức app đúng giờ. */
interface AlarmScheduler {
    val isSupported: Boolean

    /** Đặt lịch theo alarm.triggerAt, thay thế lịch cũ có cùng id. */
    fun schedule(alarm: Alarm)
    fun cancel(id: Long)
}
