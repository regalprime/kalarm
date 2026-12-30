# Bài 4: Giao diện với Compose

## Ý tưởng

Bạn không ra lệnh "đổi chữ của nhãn này". Bạn mô tả **với dữ liệu này thì màn hình trông thế nào**; dữ liệu
đổi, Compose tự gọi lại hàm và cập nhật phần khác biệt (recomposition).

```kotlin
@Composable
fun Greeting(name: String) {
    Text("Chào $name")
}
```

Hàm `@Composable` viết hoa chữ đầu, thường không trả về gì, và có thể bị gọi lại rất nhiều lần. Vì vậy
đừng đọc file hay gọi mạng trong đó.

## Bố cục

- `Column`: xếp dọc. `Row`: xếp ngang. `Box`: chồng lên nhau.
- `LazyColumn`: danh sách dài, chỉ dựng dòng đang nhìn thấy.
- `Modifier` chỉnh kích thước, lề, hành vi. **Thứ tự có ý nghĩa**: `padding` trước `clickable` thì phần lề không bấm được.

## Trạng thái

```kotlin
var showSettings by rememberSaveable { mutableStateOf(false) }
```

- `mutableStateOf`: đổi giá trị thì màn hình vẽ lại.
- `remember`: giữ giá trị giữa các lần vẽ lại. Thiếu nó, biến về giá trị đầu mỗi lần vẽ.
- `rememberSaveable`: giữ cả khi xoay màn hình.
- `by`: cho phép viết `showSettings` thay vì `showSettings.value`.

**Để trạng thái ở đâu?** Chuyện của riêng giao diện (hộp thoại đang mở, chữ đang gõ) thì để trong Composable.
Dữ liệu của app (danh sách báo thức, đồng hồ) thì để trong ViewModel.

## Dữ liệu một chiều

```
ViewModel ──uiState──► màn hình
    ▲                     │
    └──── onSkipClick ────┘
```

Màn hình không tự sửa dữ liệu, chỉ báo "người dùng vừa bấm". Có lỗi hiển thị, bạn chỉ cần xem `uiState`.

## Tách làm hai hàm

Trong [PomodoroScreen.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/ui/PomodoroScreen.kt):

- `PomodoroScreen`: lấy ViewModel, nối dây.
- `PomodoroContent`: chỉ nhận dữ liệu và hàm, rồi vẽ. Nhờ vậy `@Preview` xem được ngay trong Android Studio, không cần chạy app.

## Chuỗi và khả năng tiếp cận

- Chữ nằm trong [strings.xml](../../shared/src/commonMain/composeResources/values/strings.xml), không viết thẳng trong code.
- Nút chỉ có icon phải có mô tả (`stringResource(Res.string.alarm_delete)`) để trình đọc màn hình đọc được.

## Thử ngay
1. Đổi màu `primary` trong `KalarmTheme.kt`.
2. Thêm mốc 25 phút vào `NAP_PRESETS` trong `AlarmEditorSheet.kt`.

Trước: [Bài 3](03-coroutine-va-flow.md) · Tiếp theo: [Bài 5: Báo thức](05-bao-thuc-android.md)

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `features/pomodoro/ui/PomodoroEvent.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/ui/PomodoroEvent.kt`

- **What (là gì):** Danh sách việc người dùng làm được.
- **When (khi nào):** UI phát khi có thao tác.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** `sealed` nên thêm event mà quên xử lý là không build được.
- **How (làm thế nào):** `data object` cho event không dữ liệu, `data class` khi có.

```kotlin
package com.king.kalarm.features.pomodoro.ui

import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings

/** Những việc người dùng làm trên màn hình Pomodoro. */
sealed interface PomodoroEvent {
    data object StartPauseClicked : PomodoroEvent
    data object ResetClicked : PomodoroEvent
    data object SkipClicked : PomodoroEvent
    data class SettingsSaved(val settings: PomodoroSettings) : PomodoroEvent
}
```

### `features/pomodoro/ui/PomodoroUiState.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/ui/PomodoroUiState.kt`

- **What (là gì):** Mọi thứ màn hình cần để vẽ, và hàm chuyển từ domain.
- **When (khi nào):** Tính lại mỗi nhịp đồng hồ.
- **Where (ở đâu):** Tầng ui.
- **Why (vì sao):** Màn hình không phải tính toán, hàm thuần dễ test.
- **How (làm thế nào):** `toUiState` tính thời gian còn lại và tiến độ; `toClockText` làm tròn lên.

```kotlin
package com.king.kalarm.features.pomodoro.ui

import com.king.kalarm.features.pomodoro.domain.model.FocusStats
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import kotlin.time.Duration
import kotlin.time.Instant

/** Mọi thứ màn hình cần để vẽ, đã tính sẵn. Màn hình không phải suy nghĩ gì thêm. */
data class PomodoroUiState(
    val phase: PomodoroPhase = PomodoroPhase.Focus,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val remaining: Duration = Duration.ZERO,
    /** Phần thời gian còn lại, từ 1 (đầy) về 0 (hết giờ). */
    val progress: Float = 1f,
    val completedFocus: Int = 0,
    val settings: PomodoroSettings = PomodoroSettings(),
    val today: FocusStats = FocusStats(),
)

internal fun PomodoroState.toUiState(
    now: Instant,
    settings: PomodoroSettings,
    today: FocusStats,
): PomodoroUiState {
    // Khai báo tách cặp (destructuring): nhận hai giá trị một lúc.
    val (remaining, total) = when (timer) {
        TimerStatus.Idle -> settings.durationOf(phase).let { it to it }
        is TimerStatus.Running -> (timer.endsAt - now).coerceAtLeast(Duration.ZERO) to timer.total
        is TimerStatus.Paused -> timer.remaining to timer.total
    }
    return PomodoroUiState(
        phase = phase,
        isRunning = timer is TimerStatus.Running,
        isPaused = timer is TimerStatus.Paused,
        remaining = remaining,
        progress = (remaining / total).toFloat(),
        completedFocus = completedFocus,
        settings = settings,
        today = today,
    )
}

/** 25 phút -> "25:00". Làm tròn lên để vừa bấm bắt đầu không nhảy ngay xuống 24:59. */
internal fun Duration.toClockText(): String {
    val seconds = (inWholeMilliseconds + 999) / 1000
    return "${(seconds / 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
}
```

### `features/pomodoro/ui/PomodoroScreen.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/ui/PomodoroScreen.kt`

- **What (là gì):** Giao diện Compose của Pomodoro.
- **When (khi nào):** Vẽ lại khi state đổi.
- **Where (ở đâu):** Tầng ui; `App.kt` gọi.
- **Why (vì sao):** Tách `Screen` (có ViewModel) và `Content` (thuần) để xem Preview được.
- **How (làm thế nào):** State đi xuống qua tham số, event đi lên qua lambda.

```kotlin
package com.king.kalarm.features.pomodoro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.ui.component.PomodoroSettingsDialog
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.ic_tune
import kalarm.shared.generated.resources.pause
import kalarm.shared.generated.resources.phase_focus
import kalarm.shared.generated.resources.phase_long_break
import kalarm.shared.generated.resources.phase_short_break
import kalarm.shared.generated.resources.reset
import kalarm.shared.generated.resources.resume
import kalarm.shared.generated.resources.session_progress
import kalarm.shared.generated.resources.settings
import kalarm.shared.generated.resources.skip
import kalarm.shared.generated.resources.start
import kalarm.shared.generated.resources.today_stats
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Phần "có trạng thái": lấy ViewModel, nối dữ liệu và hành động vào phần vẽ. */
@Composable
fun PomodoroScreen(viewModel: PomodoroViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }

    PomodoroContent(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenSettings = { showSettings = true },
    )

    if (showSettings) {
        PomodoroSettingsDialog(
            initial = state.settings,
            onDismiss = { showSettings = false },
            onSave = {
                viewModel.onEvent(PomodoroEvent.SettingsSaved(it))
                showSettings = false
            },
        )
    }
}

/** Phần "không trạng thái": nhận dữ liệu, vẽ ra. Nhờ vậy xem trước được bằng @Preview. */
@Composable
private fun PomodoroContent(
    state: PomodoroUiState,
    onEvent: (PomodoroEvent) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        IconButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.End)) {
            Icon(painterResource(Res.drawable.ic_tune), stringResource(Res.string.settings))
        }

        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.size(280.dp),
                strokeWidth = 10.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.phase.title(), style = MaterialTheme.typography.titleLarge)
                Text(state.remaining.toClockText(), style = MaterialTheme.typography.displayLarge)
                Text(
                    stringResource(
                        Res.string.session_progress,
                        state.completedFocus,
                        state.settings.sessionsBeforeLongBreak,
                    ),
                )
            }
        }

        Button(onClick = { onEvent(PomodoroEvent.StartPauseClicked) }) {
            Text(
                stringResource(
                    when {
                        state.isRunning -> Res.string.pause
                        state.isPaused -> Res.string.resume
                        else -> Res.string.start
                    },
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { onEvent(PomodoroEvent.ResetClicked) }, enabled = state.isRunning || state.isPaused) {
                Text(stringResource(Res.string.reset))
            }
            OutlinedButton(onClick = { onEvent(PomodoroEvent.SkipClicked) }) { Text(stringResource(Res.string.skip)) }
        }
        Text(stringResource(Res.string.today_stats, state.today.sessions, state.today.minutes))
    }
}

@Composable
private fun PomodoroPhase.title(): String = stringResource(
    when (this) {
        PomodoroPhase.Focus -> Res.string.phase_focus
        PomodoroPhase.ShortBreak -> Res.string.phase_short_break
        PomodoroPhase.LongBreak -> Res.string.phase_long_break
    },
)

@Preview
@Composable
private fun PomodoroContentPreview() {
    KalarmTheme {
        PomodoroContent(
            state = PomodoroUiState(isRunning = true, remaining = 12.minutes, progress = 0.48f),
            onEvent = {}, onOpenSettings = {},
        )
    }
}
```

### `core/ui/KalarmTheme.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/core/ui/KalarmTheme.kt`

- **What (là gì):** Bộ màu sáng và tối.
- **When (khi nào):** Bọc ngoài cùng cây giao diện.
- **Where (ở đâu):** `core/ui`.
- **Why (vì sao):** Đổi màu một chỗ, mọi màn đổi theo.
- **How (làm thế nào):** Chọn scheme theo `isSystemInDarkTheme()`; màn hình chỉ dùng `MaterialTheme.colorScheme`.

```kotlin
package com.king.kalarm.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(primary = Color(0xFFB3362B), secondary = Color(0xFF2E6B5E))
private val DarkColors = darkColorScheme(primary = Color(0xFFFFB4A9), secondary = Color(0xFF96D3C2))

@Composable
fun KalarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
```

### `features/alarm/ui/RingingScreen.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/RingingScreen.kt`

- **What (là gì):** Màn hình lúc chuông reo.
- **When (khi nào):** Khi có báo thức đang reo.
- **Where (ở đâu):** Tầng ui; `RingingActivity` gọi.
- **Why (vì sao):** Không phụ thuộc ViewModel nên dùng được từ Activity riêng.
- **How (làm thế nào):** Nhận `label`, `onDismiss`, `onSnooze`.

```kotlin
package com.king.kalarm.features.alarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.alarm.domain.usecase.SNOOZE_DURATION
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.dismiss
import kalarm.shared.generated.resources.ringing_title
import kalarm.shared.generated.resources.snooze
import org.jetbrains.compose.resources.stringResource

/** Màn hình khi chuông đang reo. Nút to để bấm được lúc còn ngái ngủ. */
@Composable
fun RingingScreen(label: String, onDismiss: () -> Unit, onSnooze: () -> Unit) {
    KalarmTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.safeDrawingPadding().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            ) {
                Text(stringResource(Res.string.ringing_title), style = MaterialTheme.typography.displayMedium)
                Text(label, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Button(onDismiss, Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                    Text(stringResource(Res.string.dismiss), style = MaterialTheme.typography.titleLarge)
                }
                OutlinedButton(onSnooze, Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                    Text(stringResource(Res.string.snooze, SNOOZE_DURATION.inWholeMinutes.toInt()))
                }
            }
        }
    }
}

@Preview
@Composable
private fun RingingScreenPreview() = RingingScreen("Ngủ trưa", onDismiss = {}, onSnooze = {})
```

## Nâng lên chuẩn enterprise

**Trợ năng và Preview.** *What:* kiểm tra giao diện ở chữ to và chế độ tối. *When:* trước mỗi PR đổi UI. *Where:* cuối file màn hình. *Why:* lỗi tràn chữ chỉ lộ ở cấu hình này. *How:* thêm nhiều `@Preview` (`fontScale`, `uiMode`) cho hàm `Content`; nút chỉ có icon phải có `contentDescription`; vùng chạm tối thiểu 48dp.
