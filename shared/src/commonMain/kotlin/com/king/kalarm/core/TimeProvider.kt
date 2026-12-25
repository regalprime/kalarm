package com.king.kalarm.core

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/**
 * Nguồn thời gian của app.
 *
 * Code nghiệp vụ không gọi thẳng đồng hồ hệ thống mà hỏi qua interface này.
 * Nhờ vậy unit test có thể đưa vào một "đồng hồ giả" và kiểm tra báo thức 8 tiếng
 * trong vài mili giây.
 */
interface TimeProvider {
    fun now(): Instant
    fun zone(): TimeZone
}

class SystemTimeProvider : TimeProvider {
    // "= ..." là hàm một biểu thức: viết gọn của { return ... }
    override fun now(): Instant = Clock.System.now()
    override fun zone(): TimeZone = TimeZone.currentSystemDefault()
}
