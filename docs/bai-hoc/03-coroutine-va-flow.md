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
