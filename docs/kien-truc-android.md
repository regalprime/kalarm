# Kiến trúc của Kalarm

**Clean Architecture chia theo tính năng, phần UI theo MVI** (State, Event, ViewModel).
Viết cho người đã biết Flutter với Bloc.

1. [Ý tưởng trong một phút](#1-ý-tưởng-trong-một-phút)
2. [Cấu trúc thư mục](#2-cấu-trúc-thư-mục)
3. [Ba tầng](#3-ba-tầng)
4. [Tầng UI: State, Event, ViewModel, Screen](#4-tầng-ui)
5. [Theo một cú bấm từ đầu đến cuối](#5-theo-một-cú-bấm-lưu)
6. [Ba màn, ba dạng](#6-ba-màn-ba-dạng)
7. [Nối các mảnh: Koin và phần riêng của Android, iOS](#7-nối-các-mảnh)
8. [Thêm tính năng mới](#8-thêm-tính-năng-mới)
9. [So với doanh nghiệp lớn](#9-so-với-doanh-nghiệp-lớn)

## 1. Ý tưởng trong một phút

```
            event                 gọi                 gọi
  Screen ─────────► ViewModel ─────────► UseCase ─────────► Repository ─────► Room / DataStore
    ▲                   │
    └───────state───────┘
```

- **State đi xuống, event đi lên.** UI không tự sửa dữ liệu.
- **Nghiệp vụ không biết UI và database tồn tại.**

| Flutter (Bloc) | Ở đây |
|---|---|
| `State` | `XxxUiState` |
| `Event` | `XxxEvent` |
| `Bloc` | `XxxViewModel` |
| `add(event)` | `onEvent(event)` |
| `BlocBuilder` | `collectAsStateWithLifecycle()` |
| `BlocProvider` + `get_it` | Koin + `koinViewModel()` |
| use case `call()` | use case `operator fun invoke` |
| `RepositoryImpl` | `AlarmRepositoryImpl`, `PomodoroRepositoryImpl` |

## 2. Cấu trúc thư mục

Theo cách đặt tên thông dụng của Android: mỗi tính năng gồm `ui`, `domain`, `data`.

```
shared/src/commonMain/kotlin/com/king/kalarm/
├── App.kt                      4 tab
├── core/                       dùng chung: TimeProvider, database, theme
├── di/AppModule.kt             đăng ký Koin
└── features/alarm/
    ├── ui/                     AlarmScreen, RingingScreen, AlarmViewModel, AlarmUiState, AlarmEvent
    │   └── component/          AlarmEditorSheet
    ├── domain/
    │   ├── model/              Alarm, AlarmSchedule
    │   ├── repository/         AlarmRepository (interface)
    │   ├── system/             AlarmScheduler (interface tới hệ điều hành)
    │   └── usecase/            SaveAlarm, DeleteAlarm, ... mỗi file một use case
    └── data/
        ├── local/              AlarmDao, AlarmEntity
        ├── mapper/             AlarmMapper
        └── repository/         AlarmRepositoryImpl
```

- `ui` để ViewModel, State, Event **cạnh** Screen: sửa một màn thì mọi thứ ở một chỗ. `component` chứa mảnh giao diện con.
- `model` là dữ liệu của app. `AlarmEntity` là bảng Room, nên nằm ở `data/local` cạnh DAO.
- Khi có API thì thêm `data/remote/` (lớp gọi API, DTO).
- `system` không phải `repository`: nó đặt lịch, gửi thông báo, không lưu dữ liệu. Tên thư mục này là lựa chọn của dự án.

`pomodoro` theo cùng khuôn; `PomodoroController` nằm ngay trong `domain/` vì nó gom nhiều hành động dùng chung một khóa.
`focus_tracking` và `rewards` hiện chỉ có `ui`. Chỉ tạo thư mục khi có file để bỏ vào.

Phần riêng của Android ở `androidApp/`; tạo database và DataStore cho từng nền tảng ở `shared/src/androidMain`, `iosMain`.

## 3. Ba tầng

```
presentation ──► domain ◄── data, androidApp
```

| Tầng | Trả lời | Được biết | Không được biết |
|---|---|---|---|
| `presentation` | hiện ra sao | domain | DAO, SQL |
| `domain` | app làm gì | chỉ Kotlin thuần | Compose, Room, Android |
| `data` | lưu ở đâu | domain | màn hình |

**Vì sao domain ở giữa?** Đổi Room sang server, hay đổi giao diện, thì quy tắc "đủ 4 phiên thì nghỉ dài"
không phải sửa.

**Domain cần đặt lịch nhưng không được biết `AlarmManager`.** Nó khai báo điều nó cần, tầng ngoài làm:

```kotlin
// domain
interface AlarmScheduler { fun schedule(alarm: Alarm) /* ... */ }

// androidApp
class AndroidAlarmScheduler(...) : AlarmScheduler { ... }
```

Đây là *Dependency Inversion*. Nhờ vậy test chạy được với bản giả, không cần điện thoại.

Kiểm tra nhanh: mở file trong `domain/`, thấy `import android...`, `androidx.room` hay `.data.` là sai tầng.

## 4. Tầng UI

### State: mọi thứ cần để vẽ

```kotlin
data class AlarmUiState(
    val isSupported: Boolean,
    val isLoading: Boolean = true,
    val items: List<AlarmItem> = emptyList(),
)
```

Giá trị đã tính sẵn (ví dụ `ringsIn`), Screen không phải suy nghĩ.

### Event: mọi việc người dùng làm

```kotlin
sealed interface AlarmEvent {
    data class Saved(val id: Long, val label: String, val schedule: AlarmSchedule) : AlarmEvent
    data class Toggled(val alarm: Alarm, val enabled: Boolean) : AlarmEvent
    data class Deleted(val id: Long) : AlarmEvent
}
```

`sealed` nghĩa là danh sách con đã đóng: thêm event mà quên xử lý trong `when` thì **không build được**.

### ViewModel: nhận event, phát state

```kotlin
val state: StateFlow<AlarmUiState> = combine(repository.observeAll(), ticks) { ... }.stateIn(...)

fun onEvent(event: AlarmEvent) {
    viewModelScope.launch {
        when (event) {
            is AlarmEvent.Saved -> saveAlarm(event.id, event.label, event.schedule)
            is AlarmEvent.Toggled -> setAlarmEnabled(event.alarm, event.enabled)
            is AlarmEvent.Deleted -> deleteAlarm(event.id)
        }
    }
}
```

Khác Bloc một điểm: ở đây không `emit`. State được **suy ra từ database**: ghi xong, `Flow` tự phát, state tự đổi.
Màn không có database thì giữ state trong `MutableStateFlow` (xem [khuôn mẫu](khuon-mau-man-hinh.md)).

### Screen: nối và vẽ

```kotlin
@Composable
fun AlarmScreen(viewModel: AlarmViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AlarmContent(state = state, onEvent = viewModel::onEvent, ...)
}
```

`Screen` lấy ViewModel. `Content` chỉ nhận dữ liệu và hàm, nên xem Preview được.

**Không phải thứ gì cũng vào ViewModel.** "Bottom sheet đang mở cho báo thức nào" là chuyện riêng của giao diện,
nằm trong Screen bằng `rememberSaveable`.

## 5. Theo một cú bấm "Lưu"

1. `AlarmEditorSheet` gọi `onSave(label, schedule)`.
2. `AlarmScreen` đổi thành `viewModel.onEvent(AlarmEvent.Saved(id, label, schedule))`.
3. `AlarmViewModel` gọi use case `saveAlarm(...)`.
4. `SaveAlarm` tính giờ reo, gọi `repository.save`, rồi `scheduler.schedule`.
5. `AlarmRepositoryImpl` đổi `Alarm` thành `AlarmEntity` và ghi qua `AlarmDao`.
6. `AndroidAlarmScheduler` đặt lịch bằng `AlarmManager`.
7. Bảng đổi → `observeAll()` phát → `state` mới → màn vẽ lại. Không ai gọi "refresh".

## 6. Ba màn, ba dạng

| Màn | Event | Logic nằm ở | Vì sao |
|---|---|---|---|
| Alarm | có | nhiều use case | mỗi việc ghi có quy tắc riêng, độc lập |
| Pomodoro | có | một `PomodoroController` | mọi hành động sửa **cùng một** trạng thái, phải chung một khóa (`Mutex`) |
| Focus | không | ViewModel + `groupByDay` | chỉ đọc |

Kiến trúc là khuôn, không phải thủ tục: không tạo `Event` rỗng hay use case chỉ gọi lại một hàm repository.
Đội nào bắt buộc đủ tầng cho đồng nhất thì theo quy ước của đội.

## 7. Nối các mảnh

```kotlin
// di/AppModule.kt (dùng chung)
singleOf(::AlarmRepositoryImpl) bind AlarmRepository::class
factoryOf(::SaveAlarm)
viewModelOf(::AlarmViewModel)
```

- `single`: một đối tượng cho cả app. `factory`: mỗi lần xin một cái mới. `viewModelOf`: sống theo màn hình.
- Phần mỗi nền tảng tự cung cấp (database, DataStore, lịch báo thức) nằm ở `androidModule`
  trong `KalarmApplication.kt` và `iosModule` trong `IosModule.kt`.

## 8. Thêm tính năng mới

1. `domain`: data class, `interface` repository.
2. `data`: DAO hoặc API, mapper, repository impl.
3. `domain`: use case, nếu có quy tắc.
4. `presentation`: `UiState` → `Event` → `ViewModel` → `Screen`.
5. `di`: đăng ký Koin. Quên bước này thì build qua nhưng app văng khi mở màn.
6. Test use case và logic bằng repository giả.

Mẫu 4 file để sao chép: [khuôn mẫu màn hình](khuon-mau-man-hinh.md).

## 9. So với doanh nghiệp lớn

Không có chuẩn chung. Nền phổ biến là [hướng dẫn chính thức của Google](https://developer.android.com/topic/architecture)
(UI, domain không bắt buộc, data), state đi một chiều bằng ViewModel và Flow.

Khác một điểm: theo Google, interface repository nằm ở tầng `data`. Ở đây nó nằm ở `domain` (kiểu Clean Architecture,
giống cách bạn làm bên Flutter).

Dự án lớn thường thêm, Kalarm chưa cần:

- Chia module Gradle (`:core:*`, `:feature:*`) để build nhanh và chặn import chéo.
- Hilt thay Koin nếu chỉ làm Android (Hilt không chạy trên iOS).
- Xử lý lỗi và loading trong state khi gọi mạng.
- CI chạy test và lint.

Đọc thêm: [giải thích cho người mới](giai-thich-lich-su-pomodoro.md)

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `features/alarm/ui/AlarmEvent.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/AlarmEvent.kt`

- **What (là gì):** Việc người dùng làm trên màn báo thức.
- **When (khi nào):** Khi lưu, gạt công tắc, xóa.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** Một cửa vào duy nhất `onEvent`.
- **How (làm thế nào):** `sealed interface`.

```kotlin
package com.king.kalarm.features.alarm.ui

import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule

/** Những việc người dùng làm trên màn hình báo thức. */
sealed interface AlarmEvent {
    /** id = 0 là tạo mới. */
    data class Saved(val id: Long, val label: String, val schedule: AlarmSchedule) : AlarmEvent
    data class Toggled(val alarm: Alarm, val enabled: Boolean) : AlarmEvent
    data class Deleted(val id: Long) : AlarmEvent
}
```

### `features/alarm/ui/AlarmUiState.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/AlarmUiState.kt`

- **What (là gì):** State của màn báo thức.
- **When (khi nào):** Phát lại khi dữ liệu hoặc phút đổi.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** Gồm cả `isLoading`, `isSupported` để UI không đoán.
- **How (làm thế nào):** `ringsIn` tính sẵn.

```kotlin
package com.king.kalarm.features.alarm.ui

import com.king.kalarm.features.alarm.domain.model.Alarm
import kotlin.time.Duration

/** @property ringsIn còn bao lâu thì reo; null nếu đang tắt. */
data class AlarmItem(val alarm: Alarm, val ringsIn: Duration?)

/** Mọi thứ màn hình báo thức cần để vẽ. */
data class AlarmUiState(
    val isSupported: Boolean,
    val isLoading: Boolean = true,
    val items: List<AlarmItem> = emptyList(),
)
```

### `features/alarm/ui/AlarmViewModel.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/AlarmViewModel.kt`

- **What (là gì):** ViewModel màn báo thức.
- **When (khi nào):** Sống cùng màn hình.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** Chỉ điều phối, quy tắc nằm ở use case.
- **How (làm thế nào):** `combine` database với nhịp 1 giây, làm tròn phút để ít vẽ lại.

```kotlin
package com.king.kalarm.features.alarm.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.alarm.domain.repository.AlarmRepository
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.features.alarm.domain.usecase.DeleteAlarm
import com.king.kalarm.features.alarm.domain.usecase.SaveAlarm
import com.king.kalarm.features.alarm.domain.usecase.SetAlarmEnabled
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmViewModel(
    repository: AlarmRepository,
    scheduler: AlarmScheduler,
    private val time: TimeProvider,
    private val saveAlarm: SaveAlarm,
    private val setAlarmEnabled: SetAlarmEnabled,
    private val deleteAlarm: DeleteAlarm,
) : ViewModel() {

    // Phát một tín hiệu mỗi giây để cập nhật dòng "Reo sau ...".
    private val ticks = flow {
        while (true) {
            emit(Unit)
            delay(1.seconds)
        }
    }

    // combine chạy lại khi MỘT TRONG HAI nguồn đổi: danh sách báo thức hoặc thời gian.
    // StateFlow bỏ qua giá trị trùng, nhưng ringsIn đổi liên tục nên làm tròn về phút
    // để màn hình chỉ vẽ lại mỗi phút.
    val state: StateFlow<AlarmUiState> = combine(repository.observeAll(), ticks) { alarms, _ ->
        val now = time.now()
        AlarmUiState(
            isSupported = scheduler.isSupported,
            isLoading = false,
            items = alarms.map { alarm -> AlarmItem(alarm, alarm.triggerAt?.let { (it - now).floorToMinutes() }) },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlarmUiState(isSupported = scheduler.isSupported),
    )

    fun onEvent(event: AlarmEvent) {
        viewModelScope.launch {
            when (event) {
                is AlarmEvent.Saved -> saveAlarm(event.id, event.label, event.schedule)
                is AlarmEvent.Toggled -> setAlarmEnabled(event.alarm, event.enabled)
                is AlarmEvent.Deleted -> deleteAlarm(event.id)
            }
        }
    }
}

private fun Duration.floorToMinutes(): Duration = (inWholeMinutes * 60).seconds
```

### `features/alarm/ui/AlarmScreen.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/AlarmScreen.kt`

- **What (là gì):** Giao diện danh sách báo thức.
- **When (khi nào):** Vẽ theo state.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** Danh sách dài dùng `LazyColumn` với `key`.
- **How (làm thế nào):** Trạng thái giao diện tạm (sheet đang mở) giữ tại màn.

```kotlin
package com.king.kalarm.features.alarm.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import com.king.kalarm.features.alarm.ui.component.AlarmEditorSheet
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.after_summary
import kalarm.shared.generated.resources.alarm_add
import kalarm.shared.generated.resources.alarm_delete
import kalarm.shared.generated.resources.alarm_empty
import kalarm.shared.generated.resources.alarm_enabled
import kalarm.shared.generated.resources.alarm_off
import kalarm.shared.generated.resources.alarm_unsupported
import kalarm.shared.generated.resources.every_day
import kalarm.shared.generated.resources.fri
import kalarm.shared.generated.resources.ic_add
import kalarm.shared.generated.resources.ic_delete
import kalarm.shared.generated.resources.mon
import kalarm.shared.generated.resources.rings_in_hours
import kalarm.shared.generated.resources.rings_in_minutes
import kalarm.shared.generated.resources.rings_soon
import kalarm.shared.generated.resources.sat
import kalarm.shared.generated.resources.settings
import kalarm.shared.generated.resources.sun
import kalarm.shared.generated.resources.thu
import kalarm.shared.generated.resources.tue
import kalarm.shared.generated.resources.wed
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val NEW_ALARM_ID = 0L

@Composable
fun AlarmScreen(viewModel: AlarmViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // null: đóng; 0: đang thêm mới; số khác: đang sửa báo thức có id đó.
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

    AlarmContent(
        state = state,
        onAdd = { editingId = NEW_ALARM_ID },
        onEdit = { editingId = it.id },
        onEvent = viewModel::onEvent,
    )

    editingId?.let { id ->
        val alarm = state.items.find { it.alarm.id == id }?.alarm
        // Vừa xoay màn hình thì danh sách chưa kịp tải: chờ, đừng mở nhầm form trống.
        if (id == NEW_ALARM_ID || alarm != null) {
            AlarmEditorSheet(
                initial = alarm,
                onDismiss = { editingId = null },
                onSave = { label, schedule ->
                    viewModel.onEvent(AlarmEvent.Saved(id, label, schedule))
                    editingId = null
                },
            )
        }
    }
}

@Composable
private fun AlarmContent(
    state: AlarmUiState,
    onAdd: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onEvent: (AlarmEvent) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        when {
            !state.isSupported -> Message(stringResource(Res.string.alarm_unsupported))
            state.isLoading -> Unit
            state.items.isEmpty() -> Message(stringResource(Res.string.alarm_empty))
            // LazyColumn chỉ dựng các dòng đang nhìn thấy, hợp với danh sách dài.
            else -> LazyColumn(
                // Chừa chỗ phía dưới để nút + không che dòng cuối.
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // key giúp Compose nhận ra dòng nào là dòng nào khi thêm/xóa.
                items(state.items, key = { it.alarm.id }) { item ->
                    AlarmRow(
                        item = item,
                        onClick = { onEdit(item.alarm) },
                        onToggle = { onEvent(AlarmEvent.Toggled(item.alarm, it)) },
                        onDelete = { onEvent(AlarmEvent.Deleted(item.alarm.id)) },
                    )
                }
            }
        }
        if (state.isSupported) {
            FloatingActionButton(
                onClick = onAdd,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            ) {
                Icon(painterResource(Res.drawable.ic_add), stringResource(Res.string.alarm_add))
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AlarmRow(
    item: AlarmItem,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val switchDescription = stringResource(Res.string.alarm_enabled)
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.alarm.schedule.title(), style = MaterialTheme.typography.headlineSmall)
                val days = (item.alarm.schedule as? AlarmSchedule.At)?.repeatDays.orEmpty()
                if (days.isNotEmpty()) Text(days.summary())
                if (item.alarm.label.isNotEmpty()) Text(item.alarm.label)
                Text(
                    item.ringsIn.ringsInText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = item.alarm.isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.semantics { contentDescription = switchDescription },
            )
            IconButton(onClick = onDelete) {
                Icon(painterResource(Res.drawable.ic_delete), stringResource(Res.string.alarm_delete))
            }
        }
    }
}

@Composable
private fun AlarmSchedule.title(): String = when (this) {
    is AlarmSchedule.After -> stringResource(Res.string.after_summary, duration.inWholeMinutes.toInt())
    is AlarmSchedule.At -> time.toText()
}

private fun LocalTime.toText(): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

@Composable
private fun Duration?.ringsInText(): String {
    if (this == null) return stringResource(Res.string.alarm_off)
    val hours = inWholeHours.toInt()
    val minutes = (inWholeMinutes % 60).toInt()
    return when {
        hours > 0 -> stringResource(Res.string.rings_in_hours, hours, minutes)
        minutes > 0 -> stringResource(Res.string.rings_in_minutes, minutes)
        else -> stringResource(Res.string.rings_soon)
    }
}

@Composable
private fun Set<DayOfWeek>.summary(): String =
    if (size == DayOfWeek.entries.size) {
        stringResource(Res.string.every_day)
    } else {
        // stringResource là @Composable; gọi được trong map vì map là hàm inline.
        sorted().map { it.shortName() }.joinToString(" ")
    }

@Composable
internal fun DayOfWeek.shortName(): String = stringResource(
    when (this) {
        DayOfWeek.MONDAY -> Res.string.mon
        DayOfWeek.TUESDAY -> Res.string.tue
        DayOfWeek.WEDNESDAY -> Res.string.wed
        DayOfWeek.THURSDAY -> Res.string.thu
        DayOfWeek.FRIDAY -> Res.string.fri
        DayOfWeek.SATURDAY -> Res.string.sat
        DayOfWeek.SUNDAY -> Res.string.sun
    },
)

@Preview
@Composable
private fun AlarmContentPreview() {
    KalarmTheme {
        AlarmContent(
            state = AlarmUiState(
                isSupported = true,
                isLoading = false,
                items = listOf(
                    AlarmItem(Alarm(1, "Ngủ trưa", AlarmSchedule.After(20.minutes), null), null),
                    AlarmItem(
                        Alarm(2, "", AlarmSchedule.At(LocalTime(6, 30), setOf(DayOfWeek.MONDAY)), null),
                        90.minutes
                    ),
                ),
            ),
            onAdd = {}, onEdit = {}, onEvent = {},
        )
    }
}
```

### `KalarmApplication.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/KalarmApplication.kt`

- **What (là gì):** Điểm khởi động Android và module Koin riêng.
- **When (khi nào):** Trước mọi Activity, Service, Receiver.
- **Where (ở đâu):** `androidApp`.
- **Why (vì sao):** Koin phải sẵn sàng khi hệ thống đánh thức app.
- **How (làm thế nào):** Cung cấp database, DataStore, scheduler, reminder.

```kotlin
package com.king.kalarm

import android.app.Application
import com.king.kalarm.alarm.AndroidAlarmScheduler
import com.king.kalarm.alarm.RingingState
import com.king.kalarm.core.data.createDatabase
import com.king.kalarm.core.data.createPreferences
import com.king.kalarm.di.initKoin
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import com.king.kalarm.pomodoro.AndroidPomodoroReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Phần lắp ráp riêng của Android, bù vào chỗ trống mà sharedModule để lại. */
private val androidModule = module {
    single { createDatabase(androidContext()) }
    single { createPreferences(androidContext()) }
    singleOf(::AndroidAlarmScheduler) bind AlarmScheduler::class
    singleOf(::AndroidPomodoroReminder) bind PomodoroReminder::class
    singleOf(::RingingState)
    // Coroutine sống cùng app. SupervisorJob: một việc lỗi không kéo các việc khác hủy theo.
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}

/** Android tạo lớp này trước mọi Activity, Service, Receiver, nên Koin luôn sẵn sàng. */
class KalarmApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels(this)
        initKoin(androidModule) { androidContext(this@KalarmApplication) }
    }
}
```

### `di/IosModule.kt`

Đường dẫn: `shared/src/iosMain/kotlin/com/king/kalarm/di/IosModule.kt`

- **What (là gì):** Module Koin của iOS.
- **When (khi nào):** Khi mở app iOS.
- **Where (ở đâu):** `iosMain`.
- **Why (vì sao):** Phần chưa hỗ trợ dùng bản rỗng, app vẫn chạy.
- **How (làm thế nào):** `isSupported = false` để UI giải thích.

```kotlin
package com.king.kalarm.di

import com.king.kalarm.core.data.createDatabase
import com.king.kalarm.core.data.createPreferences
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import org.koin.dsl.module

val iosModule = module {
    single { createDatabase() }
    single { createPreferences() }
    single<AlarmScheduler> { UnsupportedAlarmScheduler() }
    single<PomodoroReminder> { SilentPomodoroReminder() }
}

// shortcut: iOS chưa có báo thức, màn hình sẽ hiện lời giải thích. Nâng cấp bằng AlarmKit (iOS 26+).
private class UnsupportedAlarmScheduler : AlarmScheduler {
    override val isSupported = false
    override fun schedule(alarm: Alarm) = Unit
    override fun cancel(id: Long) = Unit
}

// shortcut: iOS chỉ chuyển phiên khi app đang mở, không có thông báo. Nâng cấp bằng UNUserNotificationCenter.
private class SilentPomodoroReminder : PomodoroReminder {
    override fun update(state: PomodoroState) = Unit
    override fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase) = Unit
}
```

## Nâng lên chuẩn enterprise

Danh sách việc còn thiếu so với dự án lớn nằm ở mục 9 bên trên. Hai đoạn code dùng ngay được: `Outcome` trong [bài 2](bai-hoc/02-kien-truc.md) và `launchSafely` trong [bài 3](bai-hoc/03-coroutine-va-flow.md).
