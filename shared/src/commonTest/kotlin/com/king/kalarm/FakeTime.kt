package com.king.kalarm

import com.king.kalarm.core.TimeProvider
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** Đồng hồ giả: test tự vặn giờ bằng cách gán [current]. */
class FakeTime(
    var current: Instant,
    var timeZone: TimeZone = TimeZone.of("Asia/Ho_Chi_Minh"),
) : TimeProvider {
    override fun now() = current
    override fun zone() = timeZone
}
