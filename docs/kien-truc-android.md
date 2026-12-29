# Kiến trúc Android: doanh nghiệp tổ chức code thế nào

Viết cho người đã biết Flutter với Clean Architecture. Ví dụ lấy từ tính năng **báo thức** của dự án này.

## 1. Trả lời ngắn

Không có một kiến trúc bắt buộc. Ba tên bạn sẽ gặp nhiều nhất, và chúng **ghép với nhau** chứ không loại trừ nhau:

| Tên | Trả lời câu hỏi | Flutter tương đương |
|---|---|---|
| **MVVM** | Màn hình nói chuyện với logic thế nào? | Cubit |
| **MVI** | Như MVVM, nhưng mọi hành động gom thành một kiểu "sự kiện" | Bloc |
| **Clean Architecture** | Chia tầng ra sao, ai được phụ thuộc ai? | domain / data / presentation |

Google có [hướng dẫn kiến trúc chính thức](https://developer.android.com/topic/architecture):
tầng **UI** (màn hình + ViewModel), tầng **data** (repository), và tầng **domain** (use case) **không bắt buộc**.

Kalarm dùng **MVVM + Clean Architecture**, chia theo tính năng.

### Hai "trường phái" khác nhau ở đâu

```
Theo Google:           UI  ──►  domain (tùy chọn)  ──►  data
                       interface và impl của repository đều nằm ở data

Clean Architecture:    UI  ──►  domain  ◄──  data
                       interface nằm ở domain, impl nằm ở data
```

Kiểu bạn mô tả bên Flutter (`repository impl` implement từ `repository` ở domain) là kiểu thứ hai, và Kalarm cũng vậy.

## 2. Đối chiếu từng mảnh với Flutter

| Flutter | Android | Trong Kalarm |
|---|---|---|
| `xxx_screen.dart` | `XxxScreen.kt` (`@Composable`) | `AlarmScreen.kt` |
| `xxx_state.dart` | `data class XxxUiState` | `AlarmUiState` (nằm trong file ViewModel) |
| `xxx_cubit.dart` | `XxxViewModel.kt` | `AlarmViewModel.kt` |
| `xxx_event.dart` (Bloc) | `sealed interface XxxEvent` | không dùng |
| `BlocBuilder` | `collectAsStateWithLifecycle()` | trong `AlarmScreen` |
| use case (`call()`) | use case (`operator fun invoke`) | `AlarmUseCases.kt` |
| `abstract class Repository` | `interface XxxRepository` | `AlarmPorts.kt` |
| `RepositoryImpl` | `XxxRepositoryImpl` hoặc đặt theo công nghệ | `RoomAlarmRepository` |
| data source | DAO (Room), API service (Retrofit/Ktor) | `AlarmDao` |
| model có `fromJson` | `Entity` / `Dto` + hàm mapper | `AlarmEntity`, `AlarmMapper.kt` |
| `get_it` | Hilt (thuần Android) hoặc Koin (đa nền tảng) | Koin, `AppModule.kt` |

## 3. Cấu trúc thư mục

```
features/alarm/
├── presentation/          "hiện ra sao"
│   ├── AlarmScreen.kt
│   ├── AlarmEditorSheet.kt
│   └── AlarmViewModel.kt        (chứa cả AlarmUiState)
├── domain/                "app làm gì"  -- Kotlin thuần, không biết Room hay Android
│   ├── Alarm.kt
│   ├── AlarmPorts.kt            (interface AlarmRepository, AlarmScheduler)
│   └── AlarmUseCases.kt
└── data/                  "lưu ở đâu"
    ├── AlarmDao.kt
    ├── AlarmMapper.kt
    └── RoomAlarmRepository.kt
```

**Tách `UiState` ra file riêng được không?** Được, hai cách đều phổ biến. Kotlin không bắt mỗi class một file.
Thường state nhỏ thì để chung với ViewModel; dài quá thì tách ra `AlarmUiState.kt` (cùng thư mục, cùng `package`,
nên không phải sửa import nào).

## 4. Theo một cú bấm "Lưu" từ đầu đến cuối

```
AlarmEditorSheet ─► AlarmScreen ─► AlarmViewModel ─► SaveAlarm ─► AlarmRepository ◄─ RoomAlarmRepository ─► AlarmDao
   (bấm nút)                          (onSave)       (use case)     (interface)            (impl)           (SQLite)
                                                        └──────► AlarmScheduler ◄─ AndroidAlarmScheduler
```

**① Screen** chỉ báo lại "người dùng vừa làm gì":

```kotlin
onSave = { label, schedule -> viewModel.onSave(id, label, schedule) }
```

**② ViewModel** mở coroutine rồi giao cho use case:

```kotlin
fun onSave(id: Long, label: String, schedule: AlarmSchedule) {
    viewModelScope.launch { saveAlarm(id, label, schedule) }
}
```

**③ Use case** chứa quy tắc nghiệp vụ (rút gọn):

```kotlin
class SaveAlarm(private val repository: AlarmRepository, private val scheduler: AlarmScheduler, ...) {
    suspend operator fun invoke(id: Long, label: String, schedule: AlarmSchedule) {
        val alarm = Alarm(...)                  // tính giờ reo
        val savedId = repository.save(alarm)    // lưu trước để có id
        scheduler.schedule(alarm.copy(id = savedId))
    }
}
```

`operator fun invoke` cho phép gọi `saveAlarm(...)` như gọi hàm, giống `call()` bên Dart.

**④ Repository**: domain chỉ có bản cam kết, data hiện thực.

```kotlin
// domain
interface AlarmRepository { suspend fun save(alarm: Alarm): Long }

// data
class RoomAlarmRepository(private val dao: AlarmDao) : AlarmRepository {
    override suspend fun save(alarm: Alarm): Long { /* đổi sang Entity rồi ghi */ }
}
```

**⑤ Đường về** không ai phải gọi: bảng đổi → `observeAll()` (Flow) phát danh sách mới →
ViewModel tạo `AlarmUiState` mới → Screen vẽ lại.

### Ai nối interface với impl?

```kotlin
singleOf(::RoomAlarmRepository) bind AlarmRepository::class   // ai xin interface thì đưa bản này
factoryOf(::SaveAlarm)
viewModelOf(::AlarmViewModel)
```

## 5. Quy tắc phụ thuộc

```
presentation ──► domain ◄── data
```

- `domain` không import gì của `presentation`, `data`, Room hay Android.
- `presentation` không gọi DAO.
- Cách kiểm tra nhanh: mở một file trong `domain/`, nhìn phần `import`. Thấy `androidx.room` hay `android.*` là sai tầng.

## 6. MVVM và MVI khác nhau thế nào

MVVM (Kalarm đang dùng): mỗi hành động là một hàm.

```kotlin
viewModel.onSave(...)
viewModel.onDelete(id)
```

MVI (giống Bloc): một cửa vào duy nhất.

```kotlin
sealed interface AlarmEvent {
    data class Delete(val id: Long) : AlarmEvent
    data class Toggle(val alarm: Alarm, val enabled: Boolean) : AlarmEvent
}

fun onEvent(event: AlarmEvent) = when (event) {
    is AlarmEvent.Delete -> ...
    is AlarmEvent.Toggle -> ...
}
```

MVI dễ ghi log và theo dõi mọi thay đổi, đổi lại phải viết nhiều hơn. Màn hình ít hành động thì MVVM là đủ.

## 7. Thực tế khác "sách" ở đâu

**Không phải việc gì cũng qua use case.** `AlarmViewModel` đọc danh sách thẳng từ `repository.observeAll()`,
chỉ các thao tác *ghi* có quy tắc (lưu, bật tắt, xóa) mới có use case. Một use case chỉ gọi lại đúng một hàm
repository thì không thêm gì. Có đội bắt buộc mọi thứ qua use case cho đồng nhất: hãy theo quy ước của đội.

**Dự án lớn chia thành nhiều module Gradle**, không chỉ thư mục:

```
:app
:feature:alarm      :feature:pomodoro
:core:data          :core:domain        :core:ui
```

Lợi ích: build nhanh hơn, và module này không lỡ tay import được ruột module kia. App cỡ Kalarm chưa cần.

**Dự án cũ** có thể còn XML + Fragment thay cho Compose, `LiveData` thay cho `StateFlow`, hoặc MVP.
Đi làm bạn vẫn có thể gặp, nhưng dự án mới thường dùng Compose và Flow.

## 8. Công thức thêm một tính năng mới

1. `domain`: data class và `interface` repository.
2. `data`: DAO hoặc API, mapper, repository impl.
3. `domain`: use case, nếu có quy tắc nghiệp vụ.
4. `presentation`: `UiState` → `ViewModel` → `Screen`.
5. `di`: đăng ký trong `AppModule.kt`.
6. Test use case và logic bằng repository giả.

Tập làm: [màn lịch sử Pomodoro](lich-su-pomodoro.md) đi đúng các bước này (không cần use case vì chỉ đọc).

Đọc thêm: [giải thích cho người mới](giai-thich-lich-su-pomodoro.md) · [bài 2](bai-hoc/02-kien-truc.md)
