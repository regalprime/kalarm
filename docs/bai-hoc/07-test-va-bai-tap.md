# Bài 7: Test và bài tập

## Đọc một test

```kotlin
@Test
fun `bao thuc mot lan reo xong thi tat`() = runTest {
    save(0, "", nap)                       // chuẩn bị
    time.current = start + 20.minutes      // "tua" đồng hồ giả
    assertNotNull(fired(1))                // hành động + kiểm tra
    assertNull(only().triggerAt)
}
```

Test chạy tức thì vì thời gian, database và AlarmManager đều là đồ giả. Đó là phần thưởng của kiến trúc ở Bài 2.

- [NextTriggerTest](../../shared/src/commonTest/kotlin/com/king/kalarm/alarm/NextTriggerTest.kt): dễ nhất, đọc trước.
- [AlarmUseCasesTest](../../shared/src/commonTest/kotlin/com/king/kalarm/alarm/AlarmUseCasesTest.kt): cách viết lớp giả (fake).
- [PomodoroStateTest](../../shared/src/commonTest/kotlin/com/king/kalarm/pomodoro/PomodoroStateTest.kt): test máy trạng thái.

Chạy tất cả:

```bash
./gradlew :shared:testAndroidHostTest
```

## Bài tập, từ dễ đến khó

1. **Đổi thời gian báo lại** thành 10 phút. Chỉ sửa một hằng số; test nào báo đỏ và vì sao?
2. **Thêm "+5 phút"** cho Pomodoro đang chạy. Gợi ý: viết `fun extend(by: Duration)` trong `PomodoroState` kèm test, rồi `PomodoroController`, ViewModel, nút bấm.
3. **Sắp xếp báo thức** theo giờ reo gần nhất, báo thức tắt nằm cuối.
4. **Chọn thời gian báo lại cho từng báo thức.** Cần thêm cột vào bảng, nên phải viết migration.
5. **Biểu đồ 7 ngày** từ bảng `focus_sessions`. Gợi ý: SQL `GROUP BY`.
6. **Tiếng Anh**: thêm `values-en/strings.xml` ở cả `shared` và `androidApp`.
7. **Thông báo Pomodoro trên iOS**: thay `SilentPomodoroReminder` bằng bản dùng `UNUserNotificationCenter`.

Cách làm mỗi bài: viết test cho domain, sửa domain cho test xanh, rồi mới tới data và giao diện.

Trước: [Bài 6](06-pomodoro-va-luu-tru.md) · [Về README](../../README.md)
