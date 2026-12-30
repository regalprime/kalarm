# Bài 7: Test và bài tập

## Đọc một test

```kotlin
@Test
fun `bao thuc mot lan reo xong thi tat`() = runTest {
    save(0, "", nap)                       // chuẩn bị
    time.current = start + 20.minutes      // "tua" đồng hồ giả
    assertNotNull(fired(1))                // hành động + kiểm tra
    assertNull(only().triggerAt)
}
```

Test chạy tức thì vì thời gian, database và AlarmManager đều là đồ giả. Đó là phần thưởng của kiến trúc ở Bài 2.

- [NextTriggerTest](../../shared/src/commonTest/kotlin/com/king/kalarm/alarm/NextTriggerTest.kt): dễ nhất, đọc trước.
- [AlarmUseCasesTest](../../shared/src/commonTest/kotlin/com/king/kalarm/alarm/AlarmUseCasesTest.kt): cách viết lớp giả (fake).
- [PomodoroStateTest](../../shared/src/commonTest/kotlin/com/king/kalarm/pomodoro/PomodoroStateTest.kt): test máy trạng thái.

Chạy tất cả:

```bash
./gradlew :shared:testAndroidHostTest
```

## Bài tập, từ dễ đến khó

1. **Đổi thời gian báo lại** thành 10 phút. Chỉ sửa một hằng số; test nào báo đỏ và vì sao?
2. **Thêm "+5 phút"** cho Pomodoro đang chạy. Gợi ý: viết `fun extend(by: Duration)` trong `PomodoroState` kèm test, rồi `PomodoroController`, ViewModel, nút bấm.
3. **Sắp xếp báo thức** theo giờ reo gần nhất, báo thức tắt nằm cuối.
4. **Chọn thời gian báo lại cho từng báo thức.** Cần thêm cột vào bảng, nên phải viết migration.
5. **Biểu đồ 7 ngày** từ bảng `focus_sessions`. Gợi ý: SQL `GROUP BY`.
6. **Tiếng Anh**: thêm `values-en/strings.xml` ở cả `shared` và `androidApp`.
7. **Thông báo Pomodoro trên iOS**: thay `SilentPomodoroReminder` bằng bản dùng `UNUserNotificationCenter`.

Cách làm mỗi bài: viết test cho domain, sửa domain cho test xanh, rồi mới tới data và giao diện.

Trước: [Bài 6](06-pomodoro-va-luu-tru.md) · [Về README](../../README.md)

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `FakeTime.kt`

Đường dẫn: `shared/src/commonTest/kotlin/com/king/kalarm/FakeTime.kt`

- **What (là gì):** Đồng hồ giả.
- **When (khi nào):** Trong test.
- **Where (ở đâu):** `commonTest`.
- **Why (vì sao):** Test chạy tức thì và lặp lại được.
- **How (làm thế nào):** Gán `current` để "tua" thời gian.

```kotlin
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
```

### `alarm/NextTriggerTest.kt`

Đường dẫn: `shared/src/commonTest/kotlin/com/king/kalarm/alarm/NextTriggerTest.kt`

- **What (là gì):** Test cách tính giờ reo.
- **When (khi nào):** Mỗi lần chạy test.
- **Where (ở đâu):** `commonTest`.
- **Why (vì sao):** Logic ngày giờ dễ sai ở biên.
- **How (làm thế nào):** Đầu vào cố định, so kết quả.

```kotlin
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
```

### `alarm/AlarmUseCasesTest.kt`

Đường dẫn: `shared/src/commonTest/kotlin/com/king/kalarm/alarm/AlarmUseCasesTest.kt`

- **What (là gì):** Test các use case báo thức.
- **When (khi nào):** Mỗi lần chạy test.
- **Where (ở đâu):** `commonTest`.
- **Why (vì sao):** Kiểm tra quy tắc mà không cần điện thoại.
- **How (làm thế nào):** Repository và scheduler giả ghi vào Map; `runTest`.

```kotlin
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
```

### `pomodoro/PomodoroStateTest.kt`

Đường dẫn: `shared/src/commonTest/kotlin/com/king/kalarm/pomodoro/PomodoroStateTest.kt`

- **What (là gì):** Test máy trạng thái.
- **When (khi nào):** Mỗi lần chạy test.
- **Where (ở đâu):** `commonTest`.
- **Why (vì sao):** Chốt quy tắc chuyển pha.
- **How (làm thế nào):** Gọi hàm thuần rồi so trạng thái.

```kotlin
package com.king.kalarm.pomodoro

import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class PomodoroStateTest {
    private val now = Instant.parse("2026-01-05T12:00:00Z")
    private val settings = PomodoroSettings(sessionsBeforeLongBreak = 2)

    @Test
    fun `tam dung roi chay tiep giu nguyen thoi gian con lai`() {
        val paused = PomodoroState().start(now, settings).pause(now + 10.minutes)
        assertEquals(TimerStatus.Paused(15.minutes, 25.minutes), paused.timer)

        val resumed = paused.start(now + 1.hours, settings)
        assertEquals(TimerStatus.Running(now + 1.hours + 15.minutes, 25.minutes), resumed.timer)
    }

    @Test
    fun `du so phien thi nghi dai roi bat dau chu ky moi`() {
        val phases = generateSequence(PomodoroState()) { it.complete(now, settings) }
            .take(5).map { it.phase }.toList()
        assertEquals(
            listOf(
                PomodoroPhase.Focus, PomodoroPhase.ShortBreak,
                PomodoroPhase.Focus, PomodoroPhase.LongBreak,
                PomodoroPhase.Focus,
            ),
            phases,
        )
    }

    @Test
    fun `bo qua thi khong tinh phien`() {
        val next = PomodoroState().skip(now, settings)
        assertEquals(PomodoroState(PomodoroPhase.ShortBreak, completedFocus = 0), next)
    }

    @Test
    fun `tu dong chay phien ke tiep`() {
        val next = PomodoroState().complete(now, settings.copy(autoStartNext = true))
        assertEquals(TimerStatus.Running(now + 5.minutes, 5.minutes), next.timer)
    }

    @Test
    fun `cai dat sai thi bao loi`() {
        assertFailsWith<IllegalArgumentException> { PomodoroSettings(focusMinutes = 0) }
    }
}
```

### `pomodoro/PomodoroControllerTest.kt`

Đường dẫn: `shared/src/commonTest/kotlin/com/king/kalarm/pomodoro/PomodoroControllerTest.kt`

- **What (là gì):** Test controller, gồm tranh chấp đồng thời.
- **When (khi nào):** Mỗi lần chạy test.
- **Where (ở đâu):** `commonTest`.
- **Why (vì sao):** Lỗi tính hai lần rất khó thấy bằng tay.
- **How (làm thế nào):** Gọi `completeIfDue` ba lần cùng lúc, mong một phiên.

```kotlin
package com.king.kalarm.pomodoro

import com.king.kalarm.FakeTime
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import com.king.kalarm.features.pomodoro.domain.model.FocusSession
import com.king.kalarm.features.pomodoro.domain.model.FocusStats
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

private class FakePomodoroRepository : PomodoroRepository {
    override fun observeSessions(): Flow<List<FocusSession>> = flowOf(emptyList())

    override val state = MutableStateFlow(PomodoroState())
    override val settings = MutableStateFlow(PomodoroSettings())
    val sessions = mutableListOf<Pair<Instant, Int>>()
    override suspend fun saveState(state: PomodoroState) { this.state.value = state }
    override suspend fun saveSettings(settings: PomodoroSettings) { this.settings.value = settings }
    override suspend fun addFocusSession(finishedAt: Instant, minutes: Int) { sessions += finishedAt to minutes }
    override fun observeStatsSince(start: Instant) = flowOf(FocusStats())
}

private class FakeReminder : PomodoroReminder {
    val finished = mutableListOf<PomodoroPhase>()
    override fun update(state: PomodoroState) = Unit
    override fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase) { this.finished += finished }
}

class PomodoroControllerTest {
    private val start = Instant.parse("2026-01-05T12:00:00Z")
    private val repository = FakePomodoroRepository()
    private val reminder = FakeReminder()
    private val time = FakeTime(start)
    private val controller = PomodoroController(repository, reminder, time)

    @Test
    fun `chua het gio thi khong lam gi`() = runTest {
        controller.start()
        time.current = start + 24.minutes
        controller.completeIfDue()
        assertEquals(PomodoroPhase.Focus, repository.state.value.phase)
        assertEquals(emptyList(), reminder.finished)
    }

    @Test
    fun `nhieu noi cung bao het gio thi chi tinh mot lan`() = runTest {
        controller.start()
        time.current = start + 30.minutes
        repeat(3) { launch { controller.completeIfDue() } }
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(start + 25.minutes to 25), repository.sessions)
        assertEquals(listOf(PomodoroPhase.Focus), reminder.finished)
        assertEquals(PomodoroPhase.ShortBreak, repository.state.value.phase)
    }
}
```

## Nâng lên chuẩn enterprise

**Chuẩn test.** Tên test nói hành vi; mỗi test một lý do để hỏng; không `Thread.sleep`, không giờ thật, không mạng thật; CI chạy test cho mỗi PR:

```bash
./gradlew :shared:testAndroidHostTest :androidApp:assembleDebug
```
