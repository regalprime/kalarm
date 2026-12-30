# Khuôn mẫu viết một màn hình (kiểu Bloc)

## 1. Chọn gì?

| Cách | Giống bên Flutter | Ghi chú |
|---|---|---|
| **ViewModel + StateFlow** (MVVM) | Cubit | Google khuyến nghị, phổ biến nhất |
| **ViewModel + StateFlow + Event** (MVI) | **Bloc** | Không cần thư viện. Kalarm đang dùng cách này |
| Orbit MVI, MVIKotlin | Bloc dùng thư viện | Ít gặp hơn, học sau |
| `remember` / `mutableStateOf` | `setState` | Chỉ cho trạng thái nhỏ của giao diện |

Bạn chọn Bloc thì chọn dòng thứ hai.

| Bloc | Ở đây |
|---|---|
| `State` | `data class WaterUiState` |
| `Event` | `sealed interface WaterEvent` |
| `Bloc` | `WaterViewModel` |
| `on<Event>` | nhánh `when` trong `onEvent` |
| `emit(state.copyWith())` | `_state.update { it.copy() }` |
| `add(event)` | `onEvent(event)` |
| `BlocProvider` | Koin: `viewModelOf` + `koinViewModel()` |
| `BlocBuilder` | `collectAsStateWithLifecycle()` |
| `BlocListener` | `LaunchedEffect` + `effects.collect` |

## 2. UI lấy ViewModel thế nào?

Hai bước.

**Đăng ký một lần** trong `di/AppModule.kt`:

```kotlin
viewModelOf(::WaterViewModel)
```

**Xin trong màn hình:**

```kotlin
fun WaterScreen(viewModel: WaterViewModel = koinViewModel())
```

`koinViewModel()` tìm ViewModel đang có; chưa có thì tạo, và tự đưa các tham số của nó (use case, repository) vào.
Bạn **không** viết `WaterViewModel()` trong UI. Trong app này (không có thư viện điều hướng) ViewModel sống theo Activity,
nên chuyển tab hay xoay máy không mất state.

Dự án Android thuần dùng **Hilt**: `@HiltViewModel` trên class và `hiltViewModel()` trong màn hình. Ý tưởng y hệt.

## 3. UI tách khỏi logic thế nào?

```
WaterScreen ──(event)──► WaterViewModel ──► UseCase ──► Repository
     ▲                        │
     └───────(state)──────────┘
```

- **State đi xuống, event đi lên.** UI không tự sửa state.
- `WaterScreen` lấy ViewModel; `WaterContent` chỉ nhận `state` và `onEvent`, nên Preview được.
- ViewModel không import gì của Compose.
- Quy tắc nghiệp vụ nằm ở use case; ViewModel chỉ điều phối.

## 4. Khuôn mẫu: 4 file

Ví dụ đếm ly nước, đã build thử. Đặt trong `shared/src/commonMain/kotlin/com/king/kalarm/features/water/ui/`:
cả bốn file đặt trong `features/water/ui/`.

### `WaterUiState.kt`

```kotlin
package com.king.kalarm.features.water.ui

/** Mọi thứ màn hình cần để vẽ. */
data class WaterUiState(
    val glasses: Int = 0,
    val goal: Int = 8,
) {
    val canReset: Boolean get() = glasses > 0
}
```

### `WaterEvent.kt`

```kotlin
package com.king.kalarm.features.water.ui

/** Những việc người dùng làm trên màn hình. */
sealed interface WaterEvent {
    data object AddClicked : WaterEvent
    data object ResetClicked : WaterEvent
}

/** Việc chỉ xảy ra MỘT lần (snackbar, chuyển màn), không phải trạng thái. */
sealed interface WaterEffect {
    data object GoalReached : WaterEffect
}
```

### `WaterViewModel.kt`

```kotlin
package com.king.kalarm.features.water.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WaterViewModel : ViewModel() { // use case đưa vào đây: WaterViewModel(private val addGlass: AddGlass)

    // Bản sửa được chỉ ViewModel giữ; UI chỉ nhận bản đọc.
    private val _state = MutableStateFlow(WaterUiState())
    val state: StateFlow<WaterUiState> = _state.asStateFlow()

    private val _effects = Channel<WaterEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onEvent(event: WaterEvent) {
        when (event) {
            WaterEvent.AddClicked -> add()
            WaterEvent.ResetClicked -> _state.update { it.copy(glasses = 0) }
        }
    }

    private fun add() {
        _state.update { it.copy(glasses = it.glasses + 1) }
        if (_state.value.glasses == _state.value.goal) {
            viewModelScope.launch { _effects.send(WaterEffect.GoalReached) }
        }
    }
}
```

### `WaterScreen.kt`

```kotlin
package com.king.kalarm.features.water.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/** Nối ViewModel với giao diện. Không vẽ gì phức tạp ở đây. */
@Composable
fun WaterScreen(viewModel: WaterViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle() // ~ BlocBuilder
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) { // ~ BlocListener
        viewModel.effects.collect { effect ->
            when (effect) {
                WaterEffect.GoalReached -> snackbar.showSnackbar("Đủ nước rồi!")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        WaterContent(state, viewModel::onEvent)
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Chỉ vẽ: nhận state, báo event. Không biết ViewModel tồn tại. */
@Composable
private fun WaterContent(state: WaterUiState, onEvent: (WaterEvent) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${state.glasses} / ${state.goal} ly", style = MaterialTheme.typography.headlineMedium)
        Button(onClick = { onEvent(WaterEvent.AddClicked) }) { Text("Thêm một ly") }
        TextButton(onClick = { onEvent(WaterEvent.ResetClicked) }, enabled = state.canReset) { Text("Làm lại") }
    }
}

@Preview(showBackground = true)
@Composable
private fun WaterPreview() {
    WaterContent(WaterUiState(glasses = 3), onEvent = {})
}
```

Thêm vào `AppModule.kt`:

```kotlin
import com.king.kalarm.features.water.ui.WaterViewModel

viewModelOf(::WaterViewModel)   // trong sharedModule
```

Muốn xem chạy thật thì tạm thay một nhánh trong `when (tab)` của `App.kt` bằng `WaterScreen()`.

## 5. Tạo màn mới: làm theo thứ tự

1. Sao chép 4 file, đổi `Water` thành tên tính năng.
2. Viết **State**: màn hình cần hiển thị gì?
3. Viết **Event**: người dùng làm được gì?
4. Viết **ViewModel**: mỗi event đổi state ra sao. `when` thiếu nhánh thì không build được.
5. Vẽ **Content** theo state.
6. Đăng ký Koin.

Không có việc "chỉ một lần" (snackbar, chuyển màn) thì bỏ hẳn `Effect` và `LaunchedEffect`.
Google khuyên nên đưa cả những việc đó vào state khi không được phép mất; `Channel` là cách gọn, nhiều đội dùng.

## 6. Khi dữ liệu đến từ database

Đừng tự giữ bản sao trong `MutableStateFlow`. Đổi Flow của repository thành state, như `AlarmViewModel`:

```kotlin
val state: StateFlow<WaterUiState> = repository.observeGlasses()
    .map { WaterUiState(glasses = it) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WaterUiState())
```

Event lúc này chỉ gọi use case để ghi; database đổi thì state tự đổi.

Đọc thêm: [kiến trúc Android](kien-truc-android.md) · [giải thích cho người mới](giai-thich-lich-su-pomodoro.md)

<!-- code-day-du -->
## Giải thích 5W1H

| File / khối | What | When | Where | Why | How |
|---|---|---|---|---|---|
| `WaterUiState` | dữ liệu để vẽ | mỗi lần state đổi | `ui/` | một nguồn sự thật | `data class` + `copy` |
| `WaterEvent / Effect` | việc người dùng làm / việc xảy ra một lần | khi bấm / khi đạt mục tiêu | `ui/` | tách "đang là gì" khỏi "vừa xảy ra" | `sealed interface` |
| `WaterViewModel` | nhận event, phát state | sống cùng màn hình | `ui/` | UI không chứa logic | `MutableStateFlow` riêng, lộ ra bản chỉ đọc; `Channel` cho effect |
| `WaterScreen / Content` | nối dây / chỉ vẽ | mỗi lần vẽ | `ui/` | xem Preview được | `collectAsStateWithLifecycle`, `LaunchedEffect` |

## Test cho khuôn mẫu (chuẩn enterprise)

ViewModel không cần Android nên test chạy trên máy tính. Đã chạy đạt trên bản sao dự án.

`shared/src/commonTest/kotlin/com/king/kalarm/water/WaterViewModelTest.kt`

```kotlin
package com.king.kalarm.water

import com.king.kalarm.features.water.ui.WaterEvent
import com.king.kalarm.features.water.ui.WaterViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class WaterViewModelTest {
    private val viewModel = WaterViewModel()

    @Test
    fun `them roi lam lai`() {
        viewModel.onEvent(WaterEvent.AddClicked)
        assertEquals(1, viewModel.state.value.glasses)
        viewModel.onEvent(WaterEvent.ResetClicked)
        assertFalse(viewModel.state.value.canReset)
    }
}
```
