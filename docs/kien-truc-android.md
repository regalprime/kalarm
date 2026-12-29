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
