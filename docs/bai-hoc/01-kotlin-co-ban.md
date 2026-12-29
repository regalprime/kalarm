# Bài 1: Kotlin cơ bản

Mỗi mục có một ví dụ ngắn và chỗ dùng thật trong dự án. Bạn có thể gõ thử tại <https://play.kotlinlang.org>.

## 1. Biến: `val` và `var`

```kotlin
val name = "Kalarm"   // không gán lại được
var count = 0         // gán lại được
count = 1
```

Luôn viết `val` trước, chỉ đổi thành `var` khi thật sự cần. Càng ít thứ thay đổi thì càng ít lỗi.
Kotlin tự suy ra kiểu, nhưng bạn vẫn có thể ghi rõ: `val count: Int = 0`.

## 2. Hàm

```kotlin
fun add(a: Int, b: Int): Int {
    return a + b
}

fun add(a: Int, b: Int) = a + b            // dạng gọn, khi thân hàm chỉ là một biểu thức

fun greet(name: String = "bạn") = "Chào $name"   // tham số mặc định
greet()                // Chào bạn
greet(name = "An")  // gọi kèm tên tham số cho dễ đọc
```

`"$name"` chèn biến vào chuỗi; biểu thức dài hơn thì dùng `"${a + b}"`.

## 3. Null an toàn

Trong Kotlin, một biến bình thường **không thể** là null. Muốn cho phép thì thêm `?` vào kiểu.

```kotlin
val a: String = null    // lỗi biên dịch
val b: String? = null   // được

b.length                // lỗi biên dịch: b có thể null
b?.length               // nếu b null thì kết quả là null
b?.length ?: 0          // nếu vế trái null thì lấy 0
b?.let { println(it) }  // chỉ chạy khi b khác null
b!!.length              // "tôi chắc chắn": sai là crash, nên tránh
```

Trong dự án: `Alarm.triggerAt: Instant?`, null nghĩa là báo thức đang tắt. Trong
[AlarmUseCases.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/usecase/SaveAlarm.kt):

```kotlin
val alarm = repository.get(id) ?: return null   // không tìm thấy thì thoát hàm
```

## 4. `if` và `when` trả về giá trị

```kotlin
val text = if (count > 0) "có" else "không"

val phaseName = when (phase) {
    PomodoroPhase.Focus -> "Tập trung"
    PomodoroPhase.ShortBreak -> "Nghỉ ngắn"
    PomodoroPhase.LongBreak -> "Nghỉ dài"
}
```

Kotlin không có toán tử `a ? b : c`; dùng `if/else` như trên.

## 5. Lớp và `data class`

```kotlin
class SaveAlarm(private val repository: AlarmRepository)  // constructor nằm ngay sau tên lớp

data class FocusStats(val sessions: Int = 0, val minutes: Int = 0)

val a = FocusStats(1, 25)
val b = a.copy(sessions = 2)      // bản sao, chỉ đổi sessions
a == FocusStats(1, 25)            // true: so sánh theo nội dung
val (sessions, minutes) = a       // tách thành hai biến
```

Dùng `data class` cho thứ chỉ chứa dữ liệu, dùng `class` thường cho thứ có hành vi.

## 6. `enum` và `sealed interface`

- `enum`: danh sách cố định, mỗi giá trị giống nhau về hình dạng. Ví dụ `PomodoroPhase`.
- `sealed interface`: danh sách kiểu cố định, nhưng mỗi kiểu mang dữ liệu **khác nhau**.

```kotlin
sealed interface TimerStatus {
    data object Idle : TimerStatus
    data class Running(val endsAt: Instant, val total: Duration) : TimerStatus
    data class Paused(val remaining: Duration, val total: Duration) : TimerStatus
}
```

Vì sao không dùng một lớp với `isRunning`, `endsAt?`, `remaining?`? Vì khi đó có thể tạo ra trạng thái
vô nghĩa như "đang chạy nhưng không có giờ kết thúc". Với sealed, trạng thái sai **không viết ra được**.
Câu hay gặp ở các công ty: *make illegal states unrepresentable*.

`when` với sealed phải xử lý đủ mọi trường hợp. Thêm một kiểu mới, trình biên dịch chỉ ra từng chỗ cần sửa.

## 7. Smart cast

```kotlin
if (timer is TimerStatus.Running) {
    timer.endsAt   // Kotlin đã biết timer là Running, không cần ép kiểu
}
```

## 8. Lambda: hàm là một giá trị

```kotlin
val double = { x: Int -> x * 2 }
listOf(1, 2, 3).map { it * 2 }        // [2, 4, 6]; `it` là tham số duy nhất
listOf(1, 2, 3).filter { it > 1 }     // [2, 3]
```

Nếu tham số cuối là hàm, viết lambda ra ngoài dấu ngoặc: `launch { ... }`, `Button(onClick) { Text("OK") }`.
Kiểu của lambda viết là `(Int) -> Int`. `() -> Unit` là hàm không nhận gì và không trả gì.
`::tenHam` là cách trỏ tới một hàm có sẵn, ví dụ `viewModel::onResetClick`.

## 9. Extension function: thêm hàm cho lớp có sẵn

```kotlin
fun String.toIntIn(range: IntRange): Int? = toIntOrNull()?.takeIf { it in range }

"25".toIntIn(1..180)   // 25
"abc".toIntIn(1..180)  // null
```

Lấy từ [NumberField.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/core/ui/NumberField.kt).

## 10. Vài hàm hay gặp

| Hàm | Ý nghĩa |
|---|---|
| `x.let { }` | Dùng x trong khối, trả về kết quả khối. Hay đi với `?.` |
| `x.apply { }` | Cấu hình x, trả về chính x |
| `x.takeIf { dk }` | x nếu điều kiện đúng, ngược lại null |
| `list.orEmpty()` | Đổi null thành danh sách rỗng |
| `require(dk) { "..." }` | Báo lỗi nếu **tham số** sai |

## Tự kiểm tra
1. Vì sao `Alarm` không có biến `isEnabled` truyền vào constructor?
2. `alarm.copy(triggerAt = null)` có làm thay đổi `alarm` không?
3. Thử thêm `PomodoroPhase.Nap` rồi build. Trình biên dịch báo lỗi ở những đâu?

Tiếp theo: [Bài 2: Kiến trúc](02-kien-truc.md)
