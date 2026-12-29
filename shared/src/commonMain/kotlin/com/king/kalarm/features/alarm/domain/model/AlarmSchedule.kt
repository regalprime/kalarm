package com.king.kalarm.features.alarm.domain.model

import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Hai kiểu hẹn giờ.
 *
 * `sealed interface` khóa danh sách kiểu con trong module này, nên trình biên dịch biết
 * chắc chỉ có After và At. Khi dùng `when`, quên một trường hợp là lỗi biên dịch.
 */
sealed interface AlarmSchedule {

    /** Dậy sau một khoảng thời gian, ví dụ 20 phút. */
    data class After(val duration: Duration) : AlarmSchedule {
        init {
            // require ném IllegalArgumentException nếu điều kiện sai.
            require(duration.isPositive()) { "Thời lượng phải lớn hơn 0" }
        }
    }

    /** Dậy lúc một giờ cố định. repeatDays rỗng nghĩa là chỉ reo một lần. */
    data class At(
        val time: LocalTime,
        val repeatDays: Set<DayOfWeek> = emptySet(),
    ) : AlarmSchedule
}

val AlarmSchedule.isRepeating: Boolean
    get() = this is AlarmSchedule.At && repeatDays.isNotEmpty()

/**
 * Tính lần reo kế tiếp, luôn sau [now].
 *
 * Đây là "extension function": thêm hàm cho AlarmSchedule mà không sửa lớp đó.
 * Hàm thuần (cùng đầu vào thì luôn cùng kết quả) nên rất dễ test.
 */
fun AlarmSchedule.nextTrigger(now: Instant, zone: TimeZone): Instant = when (this) {
    is AlarmSchedule.After -> now + duration

    is AlarmSchedule.At -> {
        val today = now.toLocalDateTime(zone).date
        // Duyệt hôm nay và 7 ngày tới. Cần ngày thứ 7 cho trường hợp chỉ lặp
        // đúng thứ hôm nay nhưng giờ hẹn đã qua.
        (0..7)
            .map { offset -> today.plus(offset, DateTimeUnit.DAY) }
            .filter { date -> repeatDays.isEmpty() || date.dayOfWeek in repeatDays }
            .map { date -> LocalDateTime(date, time).toInstant(zone) }
            .first { it > now }
    }
}
