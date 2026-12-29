# Bài 2: Kiến trúc của dự án

> Thư mục đã được chia lại (ui, domain, data). Đường dẫn trong bài này có thể là bản cũ; xem [cấu trúc hiện tại](../kien-truc-android.md#2-cấu-trúc-thư-mục).

Bản đầy đủ và mới nhất: [Kiến trúc của Kalarm](../kien-truc-android.md).

## Hai module

| Module | Chứa gì |
|---|---|
| `shared` | Nghiệp vụ, lưu trữ, giao diện. Chạy trên cả Android và iOS |
| `androidApp` | Những gì chỉ Android có: AlarmManager, Service, thông báo, quyền |

Trong `shared`, thư mục quyết định code chạy ở đâu: `commonMain` (mọi nơi), `androidMain`, `iosMain`.
Trong `commonMain` không import được `android.*`: trình biên dịch giữ kiến trúc sạch giúp bạn.

## Ba tầng (Clean Architecture)

```
presentation  ──►  domain  ◄──  data / androidApp
(màn hình,         (luật          (Room, DataStore,
 ViewModel)         nghiệp vụ)     AlarmManager)
```

**Quy tắc duy nhất cần nhớ: mũi tên luôn chỉ vào `domain`.** Domain không biết ai đang dùng nó.

- **domain** trả lời "app làm gì": *báo thức một lần reo xong thì tắt*, *đủ 4 phiên thì nghỉ dài*.
- **data** trả lời "lưu ở đâu, thế nào".
- **presentation** trả lời "hiện ra sao".

Code chia theo **tính năng** trước (`alarm/`, `pomodoro/`), theo tầng sau. Sửa báo thức thì chỉ mở thư mục `alarm/`.

## Domain cần đặt lịch, nhưng không được biết AlarmManager. Làm sao?

Domain khai báo một interface, tầng ngoài hiện thực:

```kotlin
// shared, domain: "tôi cần ai đó đặt lịch được"
interface AlarmScheduler { fun schedule(alarm: Alarm) }

// androidApp: "tôi làm được, bằng AlarmManager"
class AndroidAlarmScheduler(context: Context) : AlarmScheduler { ... }

// test: "tôi giả vờ làm, chỉ ghi vào Map"
class FakeScheduler : AlarmScheduler { ... }
```

Đây là **Dependency Inversion**. Lợi ích thấy ngay: test chạy không cần điện thoại, và iOS chỉ cần viết
thêm một lớp thay vì viết lại app.

## Dependency Injection (DI) và Koin

Lớp không tự tạo thứ nó cần mà **nhận qua constructor**:

```kotlin
class SaveAlarm(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler,
    private val time: TimeProvider,
)
```

Vậy ai tạo? Koin, theo bảng hướng dẫn trong
[AppModule.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/di/AppModule.kt) và phần riêng của Android trong
[KalarmApplication.kt](../../androidApp/src/main/kotlin/com/king/kalarm/KalarmApplication.kt).
Dự án Android thuần thường dùng Hilt: cùng ý tưởng, nhưng Hilt không chạy trên iOS.

## Theo dấu một cú bấm "Lưu"

1. [AlarmEditorSheet](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/component/AlarmEditorSheet.kt) tạo `AlarmSchedule.After(20.minutes)` và gọi `onSave`; màn hình gửi `AlarmEvent.Saved`.
2. [AlarmViewModel.onEvent](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/AlarmViewModel.kt) mở coroutine, gọi use case.
3. [SaveAlarm](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/SaveAlarm.kt) tính giờ reo, lưu, rồi đặt lịch.
4. [AlarmRepositoryImpl](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/repository/AlarmRepositoryImpl.kt) đổi `Alarm` thành `AlarmEntity` và ghi vào SQLite.
5. [AndroidAlarmScheduler](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/AndroidAlarmScheduler.kt) gọi `AlarmManager`.
6. Room thấy bảng đổi, `observeAll()` phát danh sách mới, màn hình tự vẽ lại. **Không ai gọi "refresh".**

Hãy mở từng file theo thứ tự này một lần. Hiểu được luồng này là hiểu 80% dự án.

## Khi nào KHÔNG cần nhiều tầng?

App một màn hình, không lưu gì, thì một file là đủ. Tầng lớp có giá: nhiều file hơn. Nó đáng giá khi
logic đủ phức tạp để cần test, hoặc khi nhiều người cùng làm.

Trước: [Bài 1](01-kotlin-co-ban.md) · Tiếp theo: [Bài 3: Coroutine và Flow](03-coroutine-va-flow.md)
