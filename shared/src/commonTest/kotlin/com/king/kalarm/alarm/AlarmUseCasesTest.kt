package com.king.kalarm.alarm

import com.king.kalarm.FakeTime
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.features.alarm.domain.usecase.DeleteAlarm
import com.king.kalarm.features.alarm.domain.usecase.HandleAlarmFired
import com.king.kalarm.features.alarm.domain.usecase.RescheduleAlarms
import com.king.kalarm.features.alarm.domain.usecase.SaveAlarm
import com.king.kalarm.features.alarm.domain.usecase.SetAlarmEnabled
import com.king.kalarm.features.alarm.domain.usecase.SnoozeAlarm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

private class FakeRepository : AlarmRepository {
    val items = MutableStateFlow<Map<Long, Alarm>>(emptyMap())
    override fun observeAll() = items.map { it.values.toList() }
    override suspend fun get(id: Long) = items.value[id]
    override suspend fun save(alarm: Alarm): Long {
        val id = if (alarm.id == 0L) items.value.size + 1L else alarm.id
        items.value += id to alarm.copy(id = id)
        return id
    }
    override suspend fun delete(id: Long) { items.value -= id }
}

private class FakeScheduler : AlarmScheduler {
    val scheduled = mutableMapOf<Long, Instant?>()
    override val isSupported = true
    override fun schedule(alarm: Alarm) { scheduled[alarm.id] = alarm.triggerAt }
    override fun cancel(id: Long) { scheduled -= id }
}

class AlarmUseCasesTest {
    private val start = Instant.parse("2026-01-05T12:00:00+07:00") // thứ Hai
    private val repository = FakeRepository()
    private val scheduler = FakeScheduler()
    private val time = FakeTime(start)

    private val save = SaveAlarm(repository, scheduler, time)
    private val fired = HandleAlarmFired(repository, scheduler, time)
    private val nap = AlarmSchedule.After(20.minutes)
    private val mondays = AlarmSchedule.At(LocalTime(13, 0), setOf(DayOfWeek.MONDAY))

    private suspend fun only() = repository.observeAll().first().single()

    // runTest chạy coroutine trong test và tự bỏ qua các lệnh delay.
    @Test
    fun `luu thi dat lich voi id that`() = runTest {
        save(0, "  Ngủ trưa ", nap)
        assertEquals("Ngủ trưa", only().label)
        assertEquals(mapOf<Long, Instant?>(1L to start + 20.minutes), scheduler.scheduled)
    }

    @Test
    fun `bao thuc mot lan reo xong thi tat`() = runTest {
        save(0, "", nap)
        time.current = start + 20.minutes
        assertNotNull(fired(1))
        assertNull(only().triggerAt)
        assertNull(fired(1), "đã tắt thì không reo lại")
    }

    @Test
    fun `bao thuc lap dat san tuan sau ngay khi reo`() = runTest {
        save(0, "", mondays)
        time.current = start + 1.hours
        fired(1)
        assertEquals(start + 1.hours + (7 * 24).hours, scheduler.scheduled[1])
    }

    @Test
    fun `bao lai sau 5 phut`() = runTest {
        save(0, "", nap)
        time.current = start + 20.minutes
        fired(1)
        SnoozeAlarm(repository, scheduler, time)(1)
        assertEquals(start + 25.minutes, scheduler.scheduled[1])
        assertTrue(only().isEnabled)
    }

    @Test
    fun `tat va xoa deu huy lich`() = runTest {
        val setEnabled = SetAlarmEnabled(repository, scheduler, time)
        save(0, "", nap)
        setEnabled(only(), false)
        assertTrue(scheduler.scheduled.isEmpty())
        time.current = start + 1.hours
        setEnabled(only(), true)
        assertEquals(start + 1.hours + 20.minutes, scheduler.scheduled[1])
        DeleteAlarm(repository, scheduler)(1)
        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(repository.items.value.isEmpty())
    }

    @Test
    fun `khoi dong lai may - giu lich tuong lai va tat lich mot lan da lo`() = runTest {
        save(0, "lỡ", nap)
        save(0, "còn", AlarmSchedule.After(3.hours))
        save(0, "lặp", mondays)
        scheduler.scheduled.clear()
        time.current = start + 2.hours

        RescheduleAlarms(repository, scheduler, time)()

        assertNull(repository.get(1)?.triggerAt)
        assertEquals(setOf(2L, 3L), scheduler.scheduled.keys)
        assertEquals(start + 3.hours, scheduler.scheduled[2])
        assertEquals(start + 1.hours + (7 * 24).hours, scheduler.scheduled[3])
    }

    @Test
    fun `doi mui gio chi tinh lai bao thuc theo gio`() = runTest {
        save(0, "", nap)
        save(0, "", AlarmSchedule.At(LocalTime(13, 0)))
        time.timeZone = TimeZone.of("Asia/Tokyo")

        RescheduleAlarms(repository, scheduler, time)(zoneChanged = true)

        assertEquals(start + 20.minutes, scheduler.scheduled[1])
        assertEquals(Instant.parse("2026-01-06T13:00:00+09:00"), scheduler.scheduled[2])
    }
}
