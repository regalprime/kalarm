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

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `features/alarm/domain/model/Alarm.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/model/Alarm.kt`

- **What (là gì):** Entity của nghiệp vụ: một báo thức.
- **When (khi nào):** Tạo khi người dùng lưu, khi đọc từ database, khi đổi trạng thái bật/tắt.
- **Where (ở đâu):** Tầng domain. Use case, repository, ViewModel và UI đều dùng.
- **Why (vì sao):** `isEnabled` suy ra từ `triggerAt` nên hai thông tin không thể mâu thuẫn. `val` + `data class` để Flow và Compose nhận ra thay đổi.
- **How (làm thế nào):** Sửa bằng `copy(...)`. `id = 0` nghĩa là chưa lưu.

```kotlin
package com.king.kalarm.features.alarm.domain.model

import kotlin.time.Instant

/**
 * Một báo thức.
 *
 * `data class` tự sinh equals, hashCode, toString và copy.
 * `val` nghĩa là không đổi được sau khi tạo; muốn "sửa" thì tạo bản sao bằng copy(...).
 *
 * @property id 0 nghĩa là chưa lưu vào database.
 * @property triggerAt thời điểm sẽ reo. Dấu `?` cho phép null: null nghĩa là đang tắt.
 */
data class Alarm(
    val id: Long = 0,
    val label: String,
    val schedule: AlarmSchedule,
    val triggerAt: Instant?,
) {
    // Suy ra từ triggerAt thay vì lưu thêm một biến: hai thông tin không thể mâu thuẫn nhau.
    val isEnabled: Boolean get() = triggerAt != null
}
```

### `features/alarm/domain/model/AlarmSchedule.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/model/AlarmSchedule.kt`

- **What (là gì):** Hai kiểu hẹn giờ và hàm tính lần reo kế tiếp.
- **When (khi nào):** `nextTrigger` chạy khi lưu, bật, reo (nếu lặp), khởi động lại máy hoặc đổi múi giờ.
- **Where (ở đâu):** Domain, Kotlin thuần, không phụ thuộc Android.
- **Why (vì sao):** `sealed interface` buộc `when` xử lý đủ. Hàm thuần nhận `now` và `zone` nên test được mọi thời điểm.
- **How (làm thế nào):** Với `At`, duyệt hôm nay và 7 ngày tới, lấy thời điểm đầu tiên lớn hơn `now`.

```kotlin
package com.king.kalarm.features.alarm.domain.model

import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Hai kiểu hẹn giờ.
 *
 * `sealed interface` khóa danh sách kiểu con trong module này, nên trình biên dịch biết
 * chắc chỉ có After và At. Khi dùng `when`, quên một trường hợp là lỗi biên dịch.
 */
sealed interface AlarmSchedule {

    /** Dậy sau một khoảng thời gian, ví dụ 20 phút. */
    data class After(val duration: Duration) : AlarmSchedule {
        init {
            // require ném IllegalArgumentException nếu điều kiện sai.
            require(duration.isPositive()) { "Thời lượng phải lớn hơn 0" }
        }
    }

    /** Dậy lúc một giờ cố định. repeatDays rỗng nghĩa là chỉ reo một lần. */
    data class At(
        val time: LocalTime,
        val repeatDays: Set<DayOfWeek> = emptySet(),
    ) : AlarmSchedule
}

val AlarmSchedule.isRepeating: Boolean
    get() = this is AlarmSchedule.At && repeatDays.isNotEmpty()

/**
 * Tính lần reo kế tiếp, luôn sau [now].
 *
 * Đây là "extension function": thêm hàm cho AlarmSchedule mà không sửa lớp đó.
 * Hàm thuần (cùng đầu vào thì luôn cùng kết quả) nên rất dễ test.
 */
fun AlarmSchedule.nextTrigger(now: Instant, zone: TimeZone): Instant = when (this) {
    is AlarmSchedule.After -> now + duration

    is AlarmSchedule.At -> {
        val today = now.toLocalDateTime(zone).date
        // Duyệt hôm nay và 7 ngày tới. Cần ngày thứ 7 cho trường hợp chỉ lặp
        // đúng thứ hôm nay nhưng giờ hẹn đã qua.
        (0..7)
            .map { offset -> today.plus(offset, DateTimeUnit.DAY) }
            .filter { date -> repeatDays.isEmpty() || date.dayOfWeek in repeatDays }
            .map { date -> LocalDateTime(date, time).toInstant(zone) }
            .first { it > now }
    }
}
```

### `core/ui/NumberField.kt`

Đường dẫn: `shared/src/commonMain/kotlin/com/king/kalarm/core/ui/NumberField.kt`

- **What (là gì):** Ô nhập số dùng chung và hàm `toIntIn`.
- **When (khi nào):** Mỗi khi hộp thoại cần nhập số phút hoặc số phiên.
- **Where (ở đâu):** `core/ui`, được Pomodoro và báo thức dùng lại.
- **Why (vì sao):** Gom một chỗ để mọi ô số báo lỗi giống nhau.
- **How (làm thế nào):** Giữ giá trị dạng `String` để xóa trắng được; chỉ đổi sang số khi hợp lệ.

```kotlin
package com.king.kalarm.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.allowed_range
import org.jetbrains.compose.resources.stringResource

/** Đổi chữ thành số trong khoảng cho phép; null nếu không hợp lệ. */
fun String.toIntIn(range: IntRange): Int? = toIntOrNull()?.takeIf { it in range }

/** Ô nhập số. Giữ text dạng String để người dùng có thể xóa trắng rồi gõ lại. */
@Composable
fun NumberField(
    label: String,
    text: String,
    range: IntRange,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        isError = text.toIntIn(range) == null,
        supportingText = { Text(stringResource(Res.string.allowed_range, range.first, range.last)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
}
```

## Nâng lên chuẩn enterprise

**Chặn dữ liệu sai ngay khi tạo.** *What:* dùng `value class` cho giá trị có luật. *When:* giá trị được truyền qua nhiều lớp. *Where:* `domain/model`. *Why:* không nhầm với `String` khác và không tồn tại giá trị sai. *How:*

`shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/model/AlarmLabel.kt`

```kotlin
package com.king.kalarm.features.alarm.domain.model

import kotlin.jvm.JvmInline

/** Ghi chú của báo thức: đã cắt khoảng trắng và không quá [MAX] ký tự. */
@JvmInline
value class AlarmLabel private constructor(val value: String) {
    companion object {
        const val MAX = 50
        fun of(raw: String) = AlarmLabel(raw.trim().take(MAX))
    }
}
```
