package com.king.kalarm.alarm

import com.king.kalarm.features.alarm.data.toDomain
import com.king.kalarm.features.alarm.data.toEntity
import com.king.kalarm.features.alarm.domain.Alarm
import com.king.kalarm.features.alarm.domain.AlarmSchedule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

class AlarmMapperTest {
    @Test
    fun `chuyen sang entity roi chuyen ve van giu nguyen`() {
        val alarms = listOf(
            Alarm(1, "Ngủ trưa", AlarmSchedule.After(20.minutes), Instant.fromEpochMilliseconds(1_000)),
            Alarm(2, "", AlarmSchedule.At(LocalTime(0, 0)), null),
            Alarm(3, "Đi làm", AlarmSchedule.At(LocalTime(23, 59), DayOfWeek.entries.toSet()), null),
            Alarm(4, "", AlarmSchedule.At(LocalTime(6, 5), setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY)), null),
        )
        alarms.forEach { assertEquals(it, it.toEntity().toDomain()) }
    }
}
