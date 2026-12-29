package com.king.kalarm.focus_tracking

import com.king.kalarm.features.focus_tracking.presentation.groupByDay
import com.king.kalarm.features.pomodoro.domain.FocusSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class FocusHistoryTest {
    @Test
    fun `gom phien theo ngay cua mui gio may`() {
        // 17:30Z ngày 5 đã là 00:30 ngày 6 ở Việt Nam.
        val sessions = listOf(
            FocusSession(3, Instant.parse("2026-01-05T17:30:00Z"), 25),
            FocusSession(2, Instant.parse("2026-01-05T09:00:00Z"), 25),
            FocusSession(1, Instant.parse("2026-01-05T08:00:00Z"), 50),
        )

        val days = sessions.groupByDay(TimeZone.of("Asia/Ho_Chi_Minh"))

        assertEquals(listOf(LocalDate(2026, 1, 6), LocalDate(2026, 1, 5)), days.map { it.date })
        assertEquals(listOf(25, 75), days.map { it.totalMinutes })
    }
}
