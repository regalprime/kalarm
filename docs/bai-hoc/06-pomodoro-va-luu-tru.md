# Bài 6: Pomodoro và lưu trữ

## Máy trạng thái

```
            start             pause
   Idle ───────────► Running ───────► Paused
    ▲                 │   ▲             │
    │  reset          │   └── start ────┘
    └─────────────────┤
                      │ hết giờ hoặc bỏ qua
                      ▼
                  pha kế tiếp
```

Toàn bộ luật nằm trong
[PomodoroState.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/domain/model/PomodoroState.kt): không
coroutine, không Android, không database. Đọc file này trước khi đọc phần còn lại.

## Mẹo quan trọng: lưu mốc kết thúc

Cách dễ nghĩ tới là mỗi giây trừ đi 1. Cách đó sai ngay khi app bị đóng hoặc máy ngủ. Ở đây ta lưu
`endsAt = 14:25:00`, và lúc nào cần thì tính `endsAt - bây giờ`. App đóng bao lâu cũng vẫn đúng.

Vòng lặp 200 ms trong ViewModel **chỉ để vẽ lại màn hình**, không phải để đếm giờ. Khi màn hình tắt nó ngừng,
còn AlarmManager lo việc báo hết giờ.

## Hai cách lưu trữ

| | DataStore | Room |
|---|---|---|
| Dạng | Khóa - giá trị | Bảng SQL |
| Dùng cho | Cài đặt, trạng thái hiện tại | Danh sách, lịch sử, thống kê |
| Trong dự án | [PomodoroPreferences.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/data/local/PomodoroPreferences.kt) | [AlarmDao.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/local/AlarmDao.kt) |

Room kiểm tra câu SQL **lúc build**: gõ sai tên cột là không build được.

**Khi đổi cấu trúc bảng:** tăng `version` trong `AppDatabase` và viết migration. Quên bước này, app của người
dùng cũ sẽ crash khi cập nhật. Lược đồ từng phiên bản nằm trong `shared/schemas`, hãy commit chúng.

## Entity khác Domain model

`AlarmEntity` (hình dạng trong bảng) và `Alarm` (hình dạng trong nghiệp vụ) là hai lớp, nối bằng
[AlarmMapper.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/mapper/AlarmMapper.kt). SQLite không có kiểu "tập hợp các thứ
trong tuần", nên mapper nén thành một số: bit 0 là thứ Hai, bit 6 là Chủ nhật. Phần còn lại của app không phải biết chuyện này.

## `expect` / `actual`

Đôi khi mỗi nền tảng cần một bản khác. Ví dụ đơn giản nhất có sẵn trong khung:
[Platform.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/Platform.kt) khai báo `expect fun getPlatform()`, còn
`Platform.android.kt` và `Platform.ios.kt` viết phần `actual`. Dự án ưu tiên **interface + Koin** hơn vì thay được bằng bản giả khi test.

Trước: [Bài 5](05-bao-thuc-android.md) · Tiếp theo: [Bài 7: Test và bài tập](07-test-va-bai-tap.md)

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `features/pomodoro/domain/model/PomodoroState.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/domain/model/PomodoroState.kt`

- **What (là gì):** Máy trạng thái và cài đặt Pomodoro.
- **When (khi nào):** Mọi hành động đều đi qua đây.
- **Where (ở đâu):** Domain, Kotlin thuần.
- **Why (vì sao):** Lưu mốc kết thúc nên đóng app vẫn đúng giờ. `init` chặn cài đặt sai.
- **How (làm thế nào):** Mỗi hàm trả về trạng thái mới, không sửa cái cũ.

```kotlin
package com.king.kalarm.features.pomodoro.domain.model

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class PomodoroPhase { Focus, ShortBreak, LongBreak }

/** Cài đặt của người dùng. Khối init bảo đảm không bao giờ tồn tại một cài đặt sai. */
data class PomodoroSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
    val autoStartNext: Boolean = false,
) {
    init {
        require(focusMinutes in MINUTES_RANGE)
        require(shortBreakMinutes in MINUTES_RANGE)
        require(longBreakMinutes in MINUTES_RANGE)
        require(sessionsBeforeLongBreak in SESSIONS_RANGE)
    }

    fun durationOf(phase: PomodoroPhase): Duration = when (phase) {
        PomodoroPhase.Focus -> focusMinutes
        PomodoroPhase.ShortBreak -> shortBreakMinutes
        PomodoroPhase.LongBreak -> longBreakMinutes
    }.minutes

    // companion object chứa những thứ thuộc về lớp, không thuộc từng đối tượng (giống static).
    companion object {
        val MINUTES_RANGE = 1..180
        val SESSIONS_RANGE = 1..12
    }
}

/** Mỗi trạng thái chỉ mang đúng dữ liệu nó cần: Idle không thể có "giờ kết thúc". */
sealed interface TimerStatus {
    data object Idle : TimerStatus
    data class Running(val endsAt: Instant, val total: Duration) : TimerStatus
    data class Paused(val remaining: Duration, val total: Duration) : TimerStatus
}

/**
 * Máy trạng thái của Pomodoro. Bất biến: mỗi hành động trả về một trạng thái MỚI.
 *
 * Khi chạy, ta lưu MỐC KẾT THÚC chứ không giảm biến đếm mỗi giây. Dù app bị đóng 10 phút,
 * mở lại chỉ cần lấy endsAt - now là ra số đúng.
 */
data class PomodoroState(
    val phase: PomodoroPhase = PomodoroPhase.Focus,
    val timer: TimerStatus = TimerStatus.Idle,
    /** Số phiên tập trung đã xong trong chu kỳ hiện tại. */
    val completedFocus: Int = 0,
) {
    fun start(now: Instant, settings: PomodoroSettings): PomodoroState = when (timer) {
        TimerStatus.Idle -> {
            val total = settings.durationOf(phase)
            copy(timer = TimerStatus.Running(endsAt = now + total, total = total))
        }
        // Sau `is Paused`, Kotlin tự hiểu timer là Paused (smart cast), không cần ép kiểu.
        is TimerStatus.Paused ->
            copy(timer = TimerStatus.Running(endsAt = now + timer.remaining, total = timer.total))
        is TimerStatus.Running -> this
    }

    fun pause(now: Instant): PomodoroState =
        if (timer is TimerStatus.Running && timer.endsAt > now) {
            copy(timer = TimerStatus.Paused(remaining = timer.endsAt - now, total = timer.total))
        } else {
            this
        }

    fun reset(): PomodoroState = copy(timer = TimerStatus.Idle)

    fun isDue(now: Instant): Boolean = timer is TimerStatus.Running && timer.endsAt <= now

    /** Hết giờ: chuyển pha và tính phiên tập trung vừa xong. */
    fun complete(now: Instant, settings: PomodoroSettings): PomodoroState =
        advance(if (phase == PomodoroPhase.Focus) completedFocus + 1 else completedFocus, now, settings)

    /** Bỏ qua: chuyển pha nhưng KHÔNG tính là đã hoàn thành. */
    fun skip(now: Instant, settings: PomodoroSettings): PomodoroState =
        advance(completedFocus, now, settings)

    private fun advance(completed: Int, now: Instant, settings: PomodoroSettings): PomodoroState {
        val next = when (phase) {
            PomodoroPhase.Focus -> PomodoroState(
                phase = if (completed >= settings.sessionsBeforeLongBreak) {
                    PomodoroPhase.LongBreak
                } else {
                    PomodoroPhase.ShortBreak
                },
                completedFocus = completed,
            )
            PomodoroPhase.ShortBreak -> PomodoroState(completedFocus = completed)
            PomodoroPhase.LongBreak -> PomodoroState() // hết chu kỳ, đếm lại từ đầu
        }
        return if (settings.autoStartNext) next.start(now, settings) else next
    }
}
```

### `features/pomodoro/domain/repository/PomodoroRepository.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/domain/repository/PomodoroRepository.kt`

- **What (là gì):** Interface lưu trạng thái, cài đặt, lịch sử.
- **When (khi nào):** Controller và ViewModel gọi.
- **Where (ở đâu):** Domain.
- **Why (vì sao):** Che việc dữ liệu nằm ở hai kho.
- **How (làm thế nào):** `Flow` cho dữ liệu quan sát, `suspend` cho ghi.

```kotlin
package com.king.kalarm.features.pomodoro.domain.repository

import com.king.kalarm.features.pomodoro.domain.model.FocusSession
import com.king.kalarm.features.pomodoro.domain.model.FocusStats
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

interface PomodoroRepository {
    val state: Flow<PomodoroState>
    val settings: Flow<PomodoroSettings>
    suspend fun saveState(state: PomodoroState)
    suspend fun saveSettings(settings: PomodoroSettings)

    suspend fun addFocusSession(finishedAt: Instant, minutes: Int)
    fun observeStatsSince(start: Instant): Flow<FocusStats>

    /** Toàn bộ lịch sử, phiên mới nhất đứng đầu. */
    fun observeSessions(): Flow<List<FocusSession>>
}
```

### `features/pomodoro/data/local/PomodoroPreferences.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/data/local/PomodoroPreferences.kt`

- **What (là gì):** Đổi qua lại giữa model và khóa/giá trị DataStore.
- **When (khi nào):** Mỗi lần đọc hoặc ghi.
- **Where (ở đâu):** Tầng data.
- **Why (vì sao):** Tập trung tên khóa một chỗ; đổi tên khóa là mất dữ liệu cũ.
- **How (làm thế nào):** Có `ENDS_AT` là đang chạy, có `REMAINING` là tạm dừng.

```kotlin
package com.king.kalarm.features.pomodoro.data.local

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/*
 * DataStore lưu dạng khóa - giá trị. File này đổi trạng thái qua lại dạng đó.
 *
 * Trạng thái đồng hồ: có ENDS_AT là đang chạy, có REMAINING là tạm dừng, không có gì là chờ.
 */

private val FOCUS = intPreferencesKey("focus_minutes")
private val SHORT_BREAK = intPreferencesKey("short_break_minutes")
private val LONG_BREAK = intPreferencesKey("long_break_minutes")
private val SESSIONS = intPreferencesKey("sessions_before_long_break")
private val AUTO_START = booleanPreferencesKey("auto_start_next")

private val PHASE = stringPreferencesKey("phase")
private val COMPLETED = intPreferencesKey("completed_focus")
private val ENDS_AT = longPreferencesKey("ends_at_millis")
private val REMAINING = longPreferencesKey("remaining_millis")
private val TOTAL = longPreferencesKey("total_millis")

fun Preferences.toSettings(): PomodoroSettings {
    val defaults = PomodoroSettings()
    return PomodoroSettings(
        focusMinutes = this[FOCUS] ?: defaults.focusMinutes,
        shortBreakMinutes = this[SHORT_BREAK] ?: defaults.shortBreakMinutes,
        longBreakMinutes = this[LONG_BREAK] ?: defaults.longBreakMinutes,
        sessionsBeforeLongBreak = this[SESSIONS] ?: defaults.sessionsBeforeLongBreak,
        autoStartNext = this[AUTO_START] ?: defaults.autoStartNext,
    )
}

fun MutablePreferences.write(settings: PomodoroSettings) {
    this[FOCUS] = settings.focusMinutes
    this[SHORT_BREAK] = settings.shortBreakMinutes
    this[LONG_BREAK] = settings.longBreakMinutes
    this[SESSIONS] = settings.sessionsBeforeLongBreak
    this[AUTO_START] = settings.autoStartNext
}

fun Preferences.toState(): PomodoroState {
    val endsAt = this[ENDS_AT]
    val remaining = this[REMAINING]
    val total = (this[TOTAL] ?: 0).milliseconds
    return PomodoroState(
        phase = this[PHASE]?.let(PomodoroPhase::valueOf) ?: PomodoroPhase.Focus,
        timer = when {
            endsAt != null -> TimerStatus.Running(Instant.fromEpochMilliseconds(endsAt), total)
            remaining != null -> TimerStatus.Paused(remaining.milliseconds, total)
            else -> TimerStatus.Idle
        },
        completedFocus = this[COMPLETED] ?: 0,
    )
}

fun MutablePreferences.write(state: PomodoroState) {
    this[PHASE] = state.phase.name
    this[COMPLETED] = state.completedFocus
    remove(ENDS_AT)
    remove(REMAINING)
    remove(TOTAL)
    when (val timer = state.timer) {
        TimerStatus.Idle -> Unit // Unit = "không có gì đáng trả về", giống void
        is TimerStatus.Running -> {
            this[ENDS_AT] = timer.endsAt.toEpochMilliseconds()
            this[TOTAL] = timer.total.inWholeMilliseconds
        }
        is TimerStatus.Paused -> {
            this[REMAINING] = timer.remaining.inWholeMilliseconds
            this[TOTAL] = timer.total.inWholeMilliseconds
        }
    }
}
```

### `features/pomodoro/data/repository/PomodoroRepositoryImpl.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/data/repository/PomodoroRepositoryImpl.kt`

- **What (là gì):** Cài đặt repository bằng DataStore và Room.
- **When (khi nào):** Khi domain gọi.
- **Where (ở đâu):** Tầng data.
- **Why (vì sao):** Domain không cần biết hai kho.
- **How (làm thế nào):** `distinctUntilChanged` bỏ giá trị trùng.

```kotlin
package com.king.kalarm.features.pomodoro.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.king.kalarm.features.pomodoro.data.local.FocusSessionDao
import com.king.kalarm.features.pomodoro.data.local.FocusSessionEntity
import com.king.kalarm.features.pomodoro.data.local.toSettings
import com.king.kalarm.features.pomodoro.data.local.toState
import com.king.kalarm.features.pomodoro.data.local.write
import com.king.kalarm.features.pomodoro.domain.model.FocusSession
import com.king.kalarm.features.pomodoro.domain.model.FocusStats
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Che giấu việc dữ liệu nằm ở hai nơi: DataStore (trạng thái, cài đặt) và Room (lịch sử). */
class PomodoroRepositoryImpl(
    private val preferences: DataStore<Preferences>,
    private val sessions: FocusSessionDao,
) : PomodoroRepository {

    // DataStore phát lại mỗi khi BẤT KỲ khóa nào đổi; distinctUntilChanged bỏ các giá trị trùng.
    override val state: Flow<PomodoroState> =
        preferences.data.map { it.toState() }.distinctUntilChanged()

    override val settings: Flow<PomodoroSettings> =
        preferences.data.map { it.toSettings() }.distinctUntilChanged()

    override suspend fun saveState(state: PomodoroState) {
        preferences.edit { it.write(state) }
    }

    override suspend fun saveSettings(settings: PomodoroSettings) {
        preferences.edit { it.write(settings) }
    }

    override suspend fun addFocusSession(finishedAt: Instant, minutes: Int) =
        sessions.insert(
            FocusSessionEntity(finishedAtMillis = finishedAt.toEpochMilliseconds(), minutes = minutes),
        )

    override fun observeStatsSince(start: Instant): Flow<FocusStats> =
        sessions.observeStatsSince(start.toEpochMilliseconds())
            .map { FocusStats(sessions = it.sessions, minutes = it.minutes) }

    override fun observeSessions(): Flow<List<FocusSession>> =
        sessions.observeAll().map { rows ->
            rows.map { FocusSession(it.id, Instant.fromEpochMilliseconds(it.finishedAtMillis), it.minutes) }
        }
}
```

### `features/pomodoro/data/local/FocusSessionEntity.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/data/local/FocusSessionEntity.kt`

- **What (là gì):** Một dòng của bảng `focus_sessions`.
- **When (khi nào):** Khi ghi và đọc.
- **Where (ở đâu):** Tầng data.
- **Why (vì sao):** Tách khỏi model domain.
- **How (làm thế nào):** Thời gian lưu dạng epoch millis, không phụ thuộc múi giờ.

```kotlin
package com.king.kalarm.features.pomodoro.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val finishedAtMillis: Long,
    val minutes: Int,
)
```

### `features/pomodoro/data/local/FocusSessionDao.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/data/local/FocusSessionDao.kt`

- **What (là gì):** Truy vấn bảng lịch sử.
- **When (khi nào):** Ghi khi xong phiên tập trung; đọc cho thống kê.
- **Where (ở đâu):** Tầng data; Room sinh code.
- **Why (vì sao):** SQL được kiểm tra lúc build.
- **How (làm thế nào):** `COALESCE` đổi tổng NULL thành 0.

```kotlin
package com.king.kalarm.features.pomodoro.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {
    @Insert
    suspend fun insert(session: FocusSessionEntity)

    // SUM của bảng rỗng là NULL nên cần COALESCE để đổi thành 0.
    @Query(
        "SELECT COUNT(*) AS sessions, COALESCE(SUM(minutes), 0) AS minutes " +
            "FROM focus_sessions WHERE finishedAtMillis >= :startMillis",
    )
    fun observeStatsSince(startMillis: Long): Flow<FocusStatsRow>

    @Query("SELECT * FROM focus_sessions ORDER BY finishedAtMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>
}
```

### `features/pomodoro/data/local/FocusStatsRow.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/data/local/FocusStatsRow.kt`

- **What (là gì):** Kết quả câu lệnh gộp.
- **When (khi nào):** Khi thống kê hôm nay.
- **Where (ở đâu):** Tầng data.
- **Why (vì sao):** Không phải bảng nên không có `@Entity`.
- **How (làm thế nào):** Tên trường khớp bí danh trong SQL.

```kotlin
package com.king.kalarm.features.pomodoro.data.local

/** Kết quả của câu lệnh gộp (COUNT, SUM), không phải một bảng. */
data class FocusStatsRow(val sessions: Int, val minutes: Int)
```

### `features/alarm/data/local/AlarmEntity.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/local/AlarmEntity.kt`

- **What (là gì):** Một dòng bảng `alarms`.
- **When (khi nào):** Ghi và đọc báo thức.
- **Where (ở đâu):** Tầng data.
- **Why (vì sao):** Database chỉ lưu kiểu đơn giản.
- **How (làm thế nào):** Các thứ trong tuần nén thành 7 bit.

```kotlin
package com.king.kalarm.features.alarm.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Một dòng trong bảng alarms. Tách khỏi lớp Alarm của domain vì database chỉ lưu được
 * kiểu đơn giản, và để đổi cách lưu mà không ảnh hưởng nghiệp vụ.
 *
 * Đúng một trong hai cột afterMinutes / minuteOfDay có giá trị.
 */
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val label: String,
    val afterMinutes: Long?,
    val minuteOfDay: Int?,
    /** Mỗi bit là một thứ: bit 0 = thứ Hai ... bit 6 = Chủ nhật. */
    val repeatDaysMask: Int,
    val triggerAtMillis: Long?,
)
```

### `features/alarm/data/local/AlarmDao.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/local/AlarmDao.kt`

- **What (là gì):** Truy vấn bảng `alarms`.
- **When (khi nào):** Repository gọi.
- **Where (ở đâu):** Tầng data.
- **Why (vì sao):** Room sinh code, không viết tay cursor.
- **How (làm thế nào):** Tham số `:id` được gắn an toàn, không bị SQL injection.

```kotlin
package com.king.kalarm.features.alarm.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Chỉ cần khai báo; Room đọc các annotation và sinh code lúc build. */
@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY id DESC")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun get(id: Long): AlarmEntity?

    @Upsert
    suspend fun upsert(alarm: AlarmEntity): Long

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun delete(id: Long)
}
```

### `features/alarm/data/mapper/AlarmMapper.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/mapper/AlarmMapper.kt`

- **What (là gì):** Đổi giữa Entity và Domain.
- **When (khi nào):** Mỗi lần qua ranh giới database.
- **Where (ở đâu):** Tầng data.
- **Why (vì sao):** Đổi cách lưu không lan sang nghiệp vụ.
- **How (làm thế nào):** `as?`, bit mask, `checkNotNull` phát hiện dữ liệu hỏng.

```kotlin
package com.king.kalarm.features.alarm.data.mapper

import com.king.kalarm.features.alarm.data.local.AlarmEntity
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

/* Chuyển đổi giữa hình dạng trong database (Entity) và hình dạng trong nghiệp vụ (Alarm). */

fun Alarm.toEntity(): AlarmEntity {
    // `as?` là ép kiểu an toàn: không đúng kiểu thì ra null thay vì crash.
    val after = schedule as? AlarmSchedule.After
    val at = schedule as? AlarmSchedule.At
    return AlarmEntity(
        id = id,
        label = label,
        afterMinutes = after?.duration?.inWholeMinutes,
        minuteOfDay = at?.time?.let { it.hour * 60 + it.minute },
        repeatDaysMask = at?.repeatDays.orEmpty().fold(0) { mask, day -> mask or (1 shl day.ordinal) },
        triggerAtMillis = triggerAt?.toEpochMilliseconds(),
    )
}

fun AlarmEntity.toDomain(): Alarm = Alarm(
    id = id,
    label = label,
    schedule = if (afterMinutes != null) {
        AlarmSchedule.After(afterMinutes.minutes)
    } else {
        val minutes = checkNotNull(minuteOfDay) { "Báo thức $id không có giờ hẹn" }
        AlarmSchedule.At(
            time = LocalTime(minutes / 60, minutes % 60),
            repeatDays = DayOfWeek.entries.filter { repeatDaysMask and (1 shl it.ordinal) != 0 }.toSet(),
        )
    },
    triggerAt = triggerAtMillis?.let(Instant::fromEpochMilliseconds),
)
```

### `core/data/AppDatabase.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/core/data/AppDatabase.kt`

- **What (là gì):** Database Room của app.
- **When (khi nào):** Tạo một lần qua Koin.
- **Where (ở đâu):** `core/data`.
- **Why (vì sao):** Khai báo bảng và phiên bản một chỗ.
- **How (làm thế nào):** Mỗi nền tảng tạo builder, phần chung ở `buildDatabase`.

```kotlin
package com.king.kalarm.core.data

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.king.kalarm.features.alarm.data.local.AlarmDao
import com.king.kalarm.features.alarm.data.local.AlarmEntity
import com.king.kalarm.features.pomodoro.data.local.FocusSessionDao
import com.king.kalarm.features.pomodoro.data.local.FocusSessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/** Khi đổi cấu trúc bảng: tăng version và viết migration, nếu không app sẽ crash khi cập nhật. */
@Database(entities = [AlarmEntity::class, FocusSessionEntity::class], version = 1)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun focusSessionDao(): FocusSessionDao
}

// expect = "mỗi nền tảng sẽ có bản riêng". Phần actual do Room (KSP) tự sinh.
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

const val DATABASE_NAME = "kalarm.db"
const val PREFERENCES_NAME = "pomodoro.preferences_pb"

/** Mỗi nền tảng tạo builder (vì đường dẫn file khác nhau), phần cấu hình chung nằm ở đây. */
fun RoomDatabase.Builder<AppDatabase>.buildDatabase(): AppDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO) // đọc/ghi file ở luồng nền
        .build()
```

## Nâng lên chuẩn enterprise

**Migration Room.** *What:* cách nâng cấu trúc bảng. *When:* thêm cột hoặc bảng. *Where:* `core/data`. *Why:* thiếu nó thì app người dùng cũ crash. *How:* tăng `version`, thêm `.addMigrations(MIGRATION_1_2)` trong `buildDatabase()`, commit file lược đồ.

`shared/src/commonMain/kotlin/com/king/kalarm/core/data/Migrations.kt`

```kotlin
package com.king.kalarm.core.data

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Ví dụ: thêm cột thời gian báo lại cho từng báo thức. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE alarms ADD COLUMN snoozeMinutes INTEGER NOT NULL DEFAULT 5")
    }
}
```
