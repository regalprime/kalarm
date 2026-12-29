package com.king.kalarm.alarm

import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import com.king.kalarm.features.alarm.domain.model.nextTrigger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

class NextTriggerTest {
    private val zone = TimeZone.of("Asia/Ho_Chi_Minh")

    // 2026-01-05 là thứ Hai.
    private val mondayNoon = Instant.parse("2026-01-05T12:00:00+07:00")

    private fun next(schedule: AlarmSchedule) = schedule.nextTrigger(mondayNoon, zone)

    // Tên hàm đặt trong dấu ` ` được phép có khoảng trắng, đọc như một câu mô tả.
    @Test
    fun `sau 20 phut thi cong 20 phut`() =
        assertEquals(mondayNoon + 20.minutes, next(AlarmSchedule.After(20.minutes)))

    @Test
    fun `gio chua qua thi reo hom nay`() =
        assertEquals(
            Instant.parse("2026-01-05T13:30:00+07:00"),
            next(AlarmSchedule.At(LocalTime(13, 30))),
        )

    @Test
    fun `gio da qua hoac dung bay gio thi reo ngay mai`() {
        assertEquals(Instant.parse("2026-01-06T07:00:00+07:00"), next(AlarmSchedule.At(LocalTime(7, 0))))
        assertEquals(Instant.parse("2026-01-06T12:00:00+07:00"), next(AlarmSchedule.At(LocalTime(12, 0))))
    }

    @Test
    fun `lap lai thi chon thu gan nhat`() =
        assertEquals(
            Instant.parse("2026-01-07T07:00:00+07:00"),
            next(AlarmSchedule.At(LocalTime(7, 0), setOf(DayOfWeek.WEDNESDAY, DayOfWeek.SUNDAY))),
        )

    @Test
    fun `chi lap thu hom nay ma gio da qua thi doi tuan sau`() =
        assertEquals(
            Instant.parse("2026-01-12T07:00:00+07:00"),
            next(AlarmSchedule.At(LocalTime(7, 0), setOf(DayOfWeek.MONDAY))),
        )

    @Test
    fun `thoi luong bang 0 thi bao loi`() {
        assertFailsWith<IllegalArgumentException> { AlarmSchedule.After(0.minutes) }
    }
}
