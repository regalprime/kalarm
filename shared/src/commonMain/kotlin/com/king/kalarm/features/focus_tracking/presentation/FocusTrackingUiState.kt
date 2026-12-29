package com.king.kalarm.features.focus_tracking.presentation

import com.king.kalarm.features.pomodoro.domain.FocusSession
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Một dòng trong lịch sử. */
data class HistoryItem(val id: Long, val time: LocalTime, val minutes: Int)

/** Các phiên trong cùng một ngày. */
data class HistoryDay(val date: LocalDate, val items: List<HistoryItem>) {
    val totalMinutes: Int get() = items.sumOf { it.minutes }
}

data class FocusTrackingUiState(
    val isLoading: Boolean = true,
    val today: LocalDate? = null,
    val yesterday: LocalDate? = null,
    val days: List<HistoryDay> = emptyList(),
) {
    val totalSessions: Int get() = days.sumOf { it.items.size }
    val totalMinutes: Int get() = days.sumOf { it.totalMinutes }
}

/** Gom theo ngày ở múi giờ của máy. Giữ nguyên thứ tự đầu vào (mới nhất trước). */
internal fun List<FocusSession>.groupByDay(zone: TimeZone): List<HistoryDay> =
    map { it to it.finishedAt.toLocalDateTime(zone) }
        .groupBy { (_, at) -> at.date }
        .map { (date, pairs) ->
            HistoryDay(date, pairs.map { (session, at) -> HistoryItem(session.id, at.time, session.minutes) })
        }
