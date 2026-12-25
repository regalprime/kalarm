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

Trong [PomodoroScreen.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/pomodoro/presentation/PomodoroScreen.kt):

- `PomodoroScreen`: lấy ViewModel, nối dây.
- `PomodoroContent`: chỉ nhận dữ liệu và hàm, rồi vẽ. Nhờ vậy `@Preview` xem được ngay trong Android Studio, không cần chạy app.

## Chuỗi và khả năng tiếp cận

- Chữ nằm trong [strings.xml](../../shared/src/commonMain/composeResources/values/strings.xml), không viết thẳng trong code.
- Nút chỉ có icon phải có mô tả (`stringResource(Res.string.alarm_delete)`) để trình đọc màn hình đọc được.

## Thử ngay
1. Đổi màu `primary` trong `KalarmTheme.kt`.
2. Thêm mốc 25 phút vào `NAP_PRESETS` trong `AlarmEditorSheet.kt`.

Trước: [Bài 3](03-coroutine-va-flow.md) · Tiếp theo: [Bài 5: Báo thức](05-bao-thuc-android.md)
