# Bài 3: Coroutine và Flow

## Vấn đề

Giao diện chạy trên **một** luồng (main thread). Nếu luồng này bận đọc file, màn hình đứng hình.

## `suspend`: hàm biết tạm dừng

```kotlin
suspend fun save(alarm: Alarm): Long
```

Khi gặp chỗ phải chờ, hàm `suspend` nhường luồng cho việc khác, xong thì chạy tiếp đúng chỗ cũ. Code vẫn
viết từ trên xuống, không cần callback. Hàm `suspend` chỉ gọi được từ hàm `suspend` khác hoặc trong coroutine.

## `launch` và scope: bắt đầu, và biết khi nào dừng

```kotlin
fun onDelete(id: Long) {
    viewModelScope.launch { deleteAlarm(id) }
}
```

Mỗi coroutine thuộc về một **scope**. Scope hủy thì coroutine bên trong hủy theo, nên không rò rỉ.

| Scope trong dự án | Sống đến khi |
|---|---|
| `viewModelScope` | ViewModel bị hủy |
| `scope` trong `AlarmRingService` | Service dừng |
| `CoroutineScope` trong `KalarmApplication` | App bị đóng |

Chọn sai scope là lỗi thật: trong `AlarmRingService`, "Báo lại" dùng scope của app, vì service dừng ngay sau
đó và sẽ hủy việc lưu giữa chừng.

## `Flow`: nhiều giá trị theo thời gian

Hàm `suspend` trả về **một** giá trị. `Flow` phát ra **nhiều** giá trị.

```kotlin
val ticks = flow {
    while (true) {
        emit(Unit)
        delay(1.seconds)   // tạm dừng coroutine, KHÔNG làm đứng luồng
    }
}
```

Flow "lạnh": không ai nghe thì không chạy. Các phép biến đổi dùng trong dự án:

| Phép | Ý nghĩa |
|---|---|
| `map { }` | Đổi từng giá trị |
| `combine(a, b) { }` | Ghép giá trị mới nhất của nhiều Flow |
| `distinctUntilChanged()` | Bỏ giá trị trùng với giá trị trước |
| `transformLatest { }` | Có giá trị mới thì hủy việc đang làm cho giá trị cũ |
| `first()` | Lấy một giá trị rồi thôi |
| `stateIn(...)` | Biến thành `StateFlow`, luôn có giá trị hiện tại cho màn hình |

Ví dụ hay nhất để đọc là `withTicks()` trong
[PomodoroViewModel.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/ui/PomodoroViewModel.kt).

## `Mutex`: khi hai bên cùng sửa một thứ

Lúc Pomodoro hết giờ, màn hình và AlarmManager có thể cùng gọi `completeIfDue()`. Không có khóa, cả hai đọc
trạng thái cũ và một phiên bị tính thành hai. `mutex.withLock { }` cho vào từng người một. Xem
[PomodoroController.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/domain/PomodoroController.kt)
và test "nhieu noi cung bao het gio thi chi tinh mot lan".

## Tự kiểm tra
1. `delay(1000)` khác `Thread.sleep(1000)` chỗ nào?
2. Vì sao `PomodoroController` phải là `single` trong Koin?

Trước: [Bài 2](02-kien-truc.md) · Tiếp theo: [Bài 4: Compose](04-compose.md)

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `core/TimeProvider.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/core/TimeProvider.kt`

- **What (là gì):** Nguồn thời gian của app.
- **When (khi nào):** Mỗi khi cần biết "bây giờ".
- **Where (ở đâu):** `core`; use case và ViewModel nhận qua constructor.
- **Why (vì sao):** Gọi thẳng đồng hồ thì không test được báo thức 8 tiếng.
- **How (làm thế nào):** Bản thật gọi `Clock.System`; test dùng `FakeTime`.

```kotlin
package com.king.kalarm.core

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/**
 * Nguồn thời gian của app.
 *
 * Code nghiệp vụ không gọi thẳng đồng hồ hệ thống mà hỏi qua interface này.
 * Nhờ vậy unit test có thể đưa vào một "đồng hồ giả" và kiểm tra báo thức 8 tiếng
 * trong vài mili giây.
 */
interface TimeProvider {
    fun now(): Instant
    fun zone(): TimeZone
}

class SystemTimeProvider : TimeProvider {
    // "= ..." là hàm một biểu thức: viết gọn của { return ... }
    override fun now(): Instant = Clock.System.now()
    override fun zone(): TimeZone = TimeZone.currentSystemDefault()
}
```

### `features/pomodoro/domain/PomodoroController.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/domain/PomodoroController.kt`

- **What (là gì):** Điều phối mọi thay đổi trạng thái Pomodoro.
- **When (khi nào):** Bấm nút, hết giờ, máy khởi động lại.
- **Where (ở đâu):** Domain; ViewModel và BroadcastReceiver cùng gọi.
- **Why (vì sao):** Hai nơi có thể cùng báo hết giờ, nên cần một khóa chung.
- **How (làm thế nào):** `Mutex.withLock` bọc đọc, sửa, ghi. Phải là `single`.

```kotlin
package com.king.kalarm.features.pomodoro.domain

import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Điều phối Pomodoro: đọc trạng thái, áp dụng hành động, lưu, rồi cập nhật lịch nhắc.
 *
 * Báo thức tách thành nhiều use case, còn ở đây gộp vào một lớp vì mọi hành động cùng
 * đọc-sửa-ghi MỘT trạng thái và phải dùng chung một khóa.
 */
class PomodoroController(
    private val repository: PomodoroRepository,
    private val reminder: PomodoroReminder,
    private val time: TimeProvider,
) {
    val state: Flow<PomodoroState> = repository.state
    val settings: Flow<PomodoroSettings> = repository.settings

    // Giao diện và AlarmManager có thể cùng báo "hết giờ" một lúc. Mutex cho từng bên vào
    // lần lượt; bên vào sau thấy trạng thái đã đổi nên không làm gì, tránh tính hai lần.
    private val mutex = Mutex()

    suspend fun start() = change { state, settings -> state.start(time.now(), settings) }
    suspend fun pause() = change { state, _ -> state.pause(time.now()) }
    suspend fun reset() = change { state, _ -> state.reset() }
    suspend fun skip() = change { state, settings -> state.skip(time.now(), settings) }
    suspend fun updateSettings(settings: PomodoroSettings) = repository.saveSettings(settings)

    /** Chuyển pha nếu đã hết giờ. Gọi bao nhiêu lần cũng an toàn. */
    suspend fun completeIfDue() = mutex.withLock {
        val current = repository.state.first()
        val now = time.now()
        val timer = current.timer
        if (timer !is TimerStatus.Running || !current.isDue(now)) return@withLock

        val next = current.complete(now, repository.settings.first())
        repository.saveState(next)
        if (current.phase == PomodoroPhase.Focus) {
            repository.addFocusSession(timer.endsAt, timer.total.inWholeMinutes.toInt())
        }
        reminder.update(next)
        reminder.notifyFinished(finished = current.phase, next = next.phase)
    }

    /** Sau khi máy khởi động lại: xử lý phiên đã hết giờ và đặt lại lịch nhắc. */
    suspend fun restore() {
        completeIfDue()
        change { state, _ -> state }
    }

    // Tham số cuối là một hàm: "cho tôi biết cách biến trạng thái cũ thành mới".
    private suspend fun change(
        transform: (PomodoroState, PomodoroSettings) -> PomodoroState,
    ) = mutex.withLock {
        val next = transform(repository.state.first(), repository.settings.first())
        repository.saveState(next)
        reminder.update(next)
    }
}
```

### `features/pomodoro/ui/PomodoroViewModel.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/ui/PomodoroViewModel.kt`

- **What (là gì):** Giữ state của màn Pomodoro và nhận event.
- **When (khi nào):** Sống cùng màn hình, qua cả xoay máy.
- **Where (ở đâu):** Tầng ui, lấy bằng `koinViewModel()`.
- **Why (vì sao):** UI không chứa logic; state chỉ đi một chiều.
- **How (làm thế nào):** `combine` ba Flow; `transformLatest` chạy nhịp 200 ms chỉ khi đồng hồ đang chạy; `WhileSubscribed(5000)` ngừng khi không ai xem.

```kotlin
package com.king.kalarm.features.pomodoro.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.king.kalarm.core.TimeProvider
import com.king.kalarm.features.pomodoro.domain.PomodoroController
import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
import com.king.kalarm.features.pomodoro.domain.repository.PomodoroRepository
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/**
 * Cầu nối giữa domain và giao diện. ViewModel sống qua việc xoay màn hình.
 *
 * Dữ liệu chảy một chiều: màn hình gọi hàm -> trạng thái đổi -> uiState phát giá trị mới
 * -> màn hình vẽ lại.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PomodoroViewModel(
    private val controller: PomodoroController,
    private val time: TimeProvider,
    repository: PomodoroRepository,
) : ViewModel() {

    val state: StateFlow<PomodoroUiState> = combine(
        controller.state.withTicks(),
        controller.settings,
        repository.observeStatsSince(startOfToday()),
    ) { (state, now), settings, today ->
        state.toUiState(now, settings, today)
    }.stateIn(
        scope = viewModelScope,
        // Ngừng tính toán 5 giây sau khi màn hình biến mất, để đỡ tốn pin.
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PomodoroUiState(),
    )

    fun onEvent(event: PomodoroEvent) {
        // Coroutine chạy trong viewModelScope tự hủy khi ViewModel bị hủy.
        viewModelScope.launch {
            when (event) {
                PomodoroEvent.StartPauseClicked ->
                    if (state.value.isRunning) controller.pause() else controller.start()
                PomodoroEvent.ResetClicked -> controller.reset()
                PomodoroEvent.SkipClicked -> controller.skip()
                is PomodoroEvent.SettingsSaved -> controller.updateSettings(event.settings)
            }
        }
    }

    /**
     * Ghép mỗi trạng thái với giờ hiện tại, phát lại liên tục khi đồng hồ đang chạy.
     * transformLatest: có trạng thái mới thì hủy vòng lặp của trạng thái cũ.
     */
    private fun Flow<PomodoroState>.withTicks(): Flow<Pair<PomodoroState, Instant>> =
        transformLatest { state ->
            emit(state to time.now())
            while (state.timer is TimerStatus.Running) {
                if (state.isDue(time.now())) {
                    // launch riêng: completeIfDue đổi trạng thái, khiến vòng lặp này bị hủy.
                    viewModelScope.launch { controller.completeIfDue() }
                }
                delay(200.milliseconds)
                emit(state to time.now())
            }
        }

    private fun startOfToday(): Instant {
        val zone = time.zone()
        return time.now().toLocalDateTime(zone).date.atStartOfDayIn(zone)
    }
}
```

### `ReceiverExtensions.kt`

Đường dẫn: `androidApp/src/main/kotlin/com/king/kalarm/ReceiverExtensions.kt`

- **What (là gì):** Hàm chạy coroutine trong BroadcastReceiver.
- **When (khi nào):** Receiver có việc bất đồng bộ.
- **Where (ở đâu):** `androidApp`.
- **Why (vì sao):** Hệ thống có thể tắt tiến trình ngay khi `onReceive` trả về.
- **How (làm thế nào):** `goAsync()` xin thêm thời gian, xong thì `finish()`.

```kotlin
package com.king.kalarm

import android.content.BroadcastReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Chạy hàm suspend trong BroadcastReceiver.
 *
 * Bình thường app có thể bị đóng ngay khi onReceive kết thúc. goAsync() xin thêm vài giây;
 * bắt buộc gọi finish() khi xong, nên đặt trong finally để lỗi cũng vẫn chạy tới.
 */
fun BroadcastReceiver.launchAsync(scope: CoroutineScope, block: suspend () -> Unit) {
    val pending = goAsync()
    scope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}
```

## Nâng lên chuẩn enterprise

**Không để một lỗi làm văng app.** *What:* `launchSafely`. *When:* ViewModel gọi thao tác ghi. *Where:* `core/ui`. *Why:* exception không bắt trong `viewModelScope` làm crash. *How:* bắt lỗi, báo về UI hoặc log.

`shared/src/commonMain/kotlin/com/king/kalarm/core/ui/LaunchSafely.kt`

```kotlin
package com.king.kalarm.core.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Như viewModelScope.launch nhưng lỗi đi vào [onError] thay vì làm văng app. */
fun ViewModel.launchSafely(onError: (Exception) -> Unit, block: suspend () -> Unit): Job =
    viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(e)
        }
    }
```
