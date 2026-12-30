# Làm màn lịch sử Pomodoro (tab Focus)

> Thư mục đã được chia lại (ui, domain, data). Đường dẫn trong bài này có thể là bản cũ; xem [cấu trúc hiện tại](kien-truc-android.md#2-cấu-trúc-thư-mục).

> **Đã áp dụng vào code**, theo khuôn State/Event/ViewModel: tên file giờ là `FocusTracking...` thay cho `FocusHistory...`, và `uiState` thành `state`.

Chưa hiểu vì sao viết vậy? Xem [giải thích cho người mới](giai-thich-lich-su-pomodoro.md).

Màn này liệt kê các **phiên tập trung đã hoàn thành**, gom theo ngày, kèm tổng số phiên và số phút.
Phiên bị Bỏ qua, Đặt lại và giờ nghỉ **không** được ghi.

App đã lưu sẵn mỗi phiên vào bảng `focus_sessions`, nên chỉ cần **đọc ra và vẽ**. Không đổi bảng, không cần migration.

Dữ liệu đi theo đường: `Room (DAO)` → `Repository` → `ViewModel` → `Màn hình`. Làm theo đúng thứ tự dưới đây.
Trong lúc làm dở (từ bước 1 tới bước 4) app sẽ báo đỏ, đó là bình thường.

Đường dẫn `.../` là `shared/src/commonMain/kotlin/com/king/kalarm/`.

## 1. Domain: khai báo dữ liệu

File `.../features/pomodoro/domain/PomodoroPorts.kt`. Thêm dưới dòng `data class FocusStats(...)`:

```kotlin
/** Một phiên tập trung đã hoàn thành. */
data class FocusSession(val id: Long, val finishedAt: Instant, val minutes: Int)
```

Trong `interface PomodoroRepository`, thêm dưới `observeStatsSince`:

```kotlin
    /** Toàn bộ lịch sử, phiên mới nhất đứng đầu. */
    fun observeSessions(): Flow<List<FocusSession>>
```

## 2. Data: câu truy vấn

File `.../features/pomodoro/data/FocusSessionDao.kt`, thêm vào trong `interface FocusSessionDao`:

```kotlin
    @Query("SELECT * FROM focus_sessions ORDER BY finishedAtMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>
```

`Flow` nghĩa là mỗi khi bảng thay đổi, danh sách mới tự được phát ra. Bạn không phải tự tải lại.

## 3. Data: Repository

File `.../features/pomodoro/data/DefaultPomodoroRepository.kt`. Thêm import:

```kotlin
import com.king.kalarm.features.pomodoro.domain.FocusSession
```

Thêm hàm vào cuối lớp:

```kotlin
    override fun observeSessions(): Flow<List<FocusSession>> =
        sessions.observeAll().map { rows ->
            rows.map { FocusSession(it.id, Instant.fromEpochMilliseconds(it.finishedAtMillis), it.minutes) }
        }
```

## 4. Sửa repository giả trong test

`shared/src/commonTest/kotlin/com/king/kalarm/pomodoro/PomodoroControllerTest.kt` có một repository giả cũng phải có hàm mới. Thêm import:

```kotlin
import com.king.kalarm.features.pomodoro.domain.FocusSession
import kotlinx.coroutines.flow.Flow
```

Thêm vào trong `FakePomodoroRepository`:

```kotlin
    override fun observeSessions(): Flow<List<FocusSession>> = flowOf(emptyList())
```

## 5. ViewModel (file mới)

Tạo `.../features/focus_tracking/presentation/FocusHistoryViewModel.kt`:

```kotlin
package com.king.kalarm.features.focus_tracking.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.pomodoro.domain.FocusSession
import com.king.kalarm.features.pomodoro.domain.PomodoroRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.TimeZone

/** Một dòng trong lịch sử. */
data class HistoryItem(val id: Long, val time: LocalTime, val minutes: Int)

/** Các phiên trong cùng một ngày. */
data class HistoryDay(val date: LocalDate, val items: List<HistoryItem>) {
    val totalMinutes: Int get() = items.sumOf { it.minutes }
}

data class FocusHistoryUiState(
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

class FocusHistoryViewModel(
    repository: PomodoroRepository,
    time: TimeProvider,
) : ViewModel() {

    val uiState: StateFlow<FocusHistoryUiState> = repository.observeSessions()
        .map { sessions ->
            // Tính "hôm nay" mỗi lần dữ liệu phát lại, để qua nửa đêm vẫn đúng khi mở lại tab.
            val today = time.now().toLocalDateTime(time.zone()).date
            FocusHistoryUiState(
                isLoading = false,
                today = today,
                yesterday = today.minus(1, DateTimeUnit.DAY),
                days = sessions.groupByDay(time.zone()),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusHistoryUiState())
}
```

## 6. Màn hình (thay toàn bộ file)

`.../features/focus_tracking/presentation/FocusTracking.kt`:

```kotlin
package com.king.kalarm.features.focus_tracking.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.core.ui.KalarmTheme
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.history_empty
import kalarm.shared.generated.resources.history_finished_at
import kalarm.shared.generated.resources.history_summary
import kalarm.shared.generated.resources.history_today
import kalarm.shared.generated.resources.history_total
import kalarm.shared.generated.resources.history_yesterday
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun FocusTrackingScreen(viewModel: FocusHistoryViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FocusHistoryContent(state)
}

@Composable
private fun FocusHistoryContent(state: FocusHistoryUiState) {
    if (state.isLoading) return
    if (state.days.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(Res.string.history_empty), textAlign = TextAlign.Center)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { SummaryCard(state.totalSessions, state.totalMinutes) }
        state.days.forEach { day ->
            item(key = day.date.toString()) { DayHeader(day, state) }
            items(day.items, key = { it.id }) { SessionRow(it) }
        }
    }
}

@Composable
private fun SummaryCard(sessions: Int, minutes: Int) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(Res.string.history_total), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.history_summary, sessions, minutes),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DayHeader(day: HistoryDay, state: FocusHistoryUiState) {
    val name = when (day.date) {
        state.today -> stringResource(Res.string.history_today)
        state.yesterday -> stringResource(Res.string.history_yesterday)
        else -> day.date.toText()
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(Res.string.history_summary, day.items.size, day.totalMinutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SessionRow(item: HistoryItem) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.history_finished_at, item.time.toText()), Modifier.weight(1f))
            Text("${item.minutes}\u2032", style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun LocalTime.toText(): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

private fun LocalDate.toText(): String =
    "${day.toString().padStart(2, '0')}/${(month.ordinal + 1).toString().padStart(2, '0')}/$year"

@Preview(showBackground = true)
@Composable
private fun FocusHistoryPreview() {
    val today = LocalDate(2026, 1, 5)
    KalarmTheme {
        FocusHistoryContent(
            FocusHistoryUiState(
                isLoading = false,
                today = today,
                days = listOf(
                    HistoryDay(today, listOf(HistoryItem(2, LocalTime(10, 5), 25), HistoryItem(1, LocalTime(9, 30), 25))),
                ),
            ),
        )
    }
}
```

## 7. Chữ và Koin

`shared/src/commonMain/composeResources/values/strings.xml`, thêm trước `</resources>`:

```xml
    <string name="history_empty">Chưa có phiên nào. Hoàn thành một phiên Pomodoro để thấy ở đây.</string>
    <string name="history_total">Tổng cộng</string>
    <string name="history_summary">%1$d phiên · %2$d phút</string>
    <string name="history_today">Hôm nay</string>
    <string name="history_yesterday">Hôm qua</string>
    <string name="history_finished_at">Xong lúc %1$s</string>
```

Sau đó bấm `⌘F9` để Studio sinh ra `Res.string.history_...`.

`.../di/AppModule.kt`, thêm import và một dòng cạnh các `viewModelOf` khác:

```kotlin
import com.king.kalarm.features.focus_tracking.presentation.FocusHistoryViewModel
```

```kotlin
    viewModelOf(::FocusHistoryViewModel)
```

Quên dòng này thì build vẫn qua nhưng **app văng khi mở tab Focus**.

## 8. Test (file mới)

Tạo `shared/src/commonTest/kotlin/com/king/kalarm/focus_tracking/FocusHistoryTest.kt`:

```kotlin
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
```

## Chạy thử

```bash
./gradlew :shared:testAndroidHostTest
```

Rồi Run app, vào Pomodoro, đặt thời gian tập trung 1 phút, chờ hết giờ và mở tab Focus.

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

Các mục phía trên dùng tên file cũ. **Khi chép code, dùng bản dưới đây.**

### `features/pomodoro/domain/model/FocusSession.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/domain/model/FocusSession.kt`

- **What (là gì):** Một phiên tập trung đã xong.
- **When (khi nào):** Đọc lịch sử.
- **Where (ở đâu):** Domain.
- **Why (vì sao):** Dùng `Instant` để độc lập múi giờ.
- **How (làm thế nào):** `data class`.

```kotlin
package com.king.kalarm.features.pomodoro.domain.model

import kotlin.time.Instant

/** Một phiên tập trung đã hoàn thành. */
data class FocusSession(val id: Long, val finishedAt: Instant, val minutes: Int)
```

### `features/focus_tracking/ui/FocusTrackingUiState.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/focus_tracking/ui/FocusTrackingUiState.kt`

- **What (là gì):** State màn lịch sử và hàm gom theo ngày.
- **When (khi nào):** Khi bảng lịch sử đổi.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** Tổng được suy ra nên không lệch.
- **How (làm thế nào):** `groupByDay` đổi sang giờ địa phương rồi `groupBy`.

```kotlin
package com.king.kalarm.features.focus_tracking.ui

import com.king.kalarm.features.pomodoro.domain.model.FocusSession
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
```

### `features/focus_tracking/ui/FocusTrackingViewModel.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/focus_tracking/ui/FocusTrackingViewModel.kt`

- **What (là gì):** ViewModel màn lịch sử.
- **When (khi nào):** Mở tab Focus.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** Màn chỉ đọc nên không cần Event.
- **How (làm thế nào):** `map` rồi `stateIn`.

```kotlin
package com.king.kalarm.features.focus_tracking.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

class FocusTrackingViewModel(
    repository: PomodoroRepository,
    time: TimeProvider,
) : ViewModel() {

    val state: StateFlow<FocusTrackingUiState> = repository.observeSessions()
        .map { sessions ->
            // Tính "hôm nay" mỗi lần dữ liệu phát lại, để qua nửa đêm vẫn đúng khi mở lại tab.
            val today = time.now().toLocalDateTime(time.zone()).date
            FocusTrackingUiState(
                isLoading = false,
                today = today,
                yesterday = today.minus(1, DateTimeUnit.DAY),
                days = sessions.groupByDay(time.zone()),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusTrackingUiState())
}
```

### `features/focus_tracking/ui/FocusTrackingScreen.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/focus_tracking/ui/FocusTrackingScreen.kt`

- **What (là gì):** Giao diện lịch sử.
- **When (khi nào):** Vẽ theo state.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** Xử lý đủ ba trạng thái: đang tải, trống, có dữ liệu.
- **How (làm thế nào):** `LazyColumn` có `key` ổn định.

```kotlin
package com.king.kalarm.features.focus_tracking.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.core.ui.KalarmTheme
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.history_empty
import kalarm.shared.generated.resources.history_finished_at
import kalarm.shared.generated.resources.history_summary
import kalarm.shared.generated.resources.history_today
import kalarm.shared.generated.resources.history_total
import kalarm.shared.generated.resources.history_yesterday
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun FocusTrackingScreen(viewModel: FocusTrackingViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FocusTrackingContent(state)
}

@Composable
private fun FocusTrackingContent(state: FocusTrackingUiState) {
    if (state.isLoading) return
    if (state.days.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(Res.string.history_empty), textAlign = TextAlign.Center)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { SummaryCard(state.totalSessions, state.totalMinutes) }
        state.days.forEach { day ->
            item(key = day.date.toString()) { DayHeader(day, state) }
            items(day.items, key = { it.id }) { SessionRow(it) }
        }
    }
}

@Composable
private fun SummaryCard(sessions: Int, minutes: Int) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(Res.string.history_total), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.history_summary, sessions, minutes),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DayHeader(day: HistoryDay, state: FocusTrackingUiState) {
    val name = when (day.date) {
        state.today -> stringResource(Res.string.history_today)
        state.yesterday -> stringResource(Res.string.history_yesterday)
        else -> day.date.toText()
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(Res.string.history_summary, day.items.size, day.totalMinutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SessionRow(item: HistoryItem) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.history_finished_at, item.time.toText()), Modifier.weight(1f))
            Text("${item.minutes}\u2032", style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun LocalTime.toText(): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

private fun LocalDate.toText(): String =
    "${day.toString().padStart(2, '0')}/${(month.ordinal + 1).toString().padStart(2, '0')}/$year"

@Preview(showBackground = true)
@Composable
private fun FocusTrackingPreview() {
    val today = LocalDate(2026, 1, 5)
    KalarmTheme {
        FocusTrackingContent(
            FocusTrackingUiState(
                isLoading = false,
                today = today,
                days = listOf(
                    HistoryDay(today, listOf(HistoryItem(2, LocalTime(10, 5), 25), HistoryItem(1, LocalTime(9, 30), 25))),
                ),
            ),
        )
    }
}
```

### `focus_tracking/FocusHistoryTest.kt`

Đường dẫn: `shared/src/commonTest/kotlin/com/king/kalarm/focus_tracking/FocusHistoryTest.kt`

- **What (là gì):** Test gom theo ngày.
- **When (khi nào):** Chạy test.
- **Where (ở đâu):** `commonTest`.
- **Why (vì sao):** Múi giờ là nguồn lỗi phổ biến.
- **How (làm thế nào):** 17:30Z rơi sang ngày hôm sau ở Việt Nam.

```kotlin
package com.king.kalarm.focus_tracking

import com.king.kalarm.features.focus_tracking.ui.groupByDay
import com.king.kalarm.features.pomodoro.domain.model.FocusSession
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
```
