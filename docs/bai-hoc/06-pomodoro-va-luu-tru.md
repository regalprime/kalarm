# Bài 6: Pomodoro và lưu trữ

## Máy trạng thái

```
            start             pause
   Idle ───────────► Running ───────► Paused
    ▲                 │   ▲             │
    │  reset          │   └── start ────┘
    └─────────────────┤
                      │ hết giờ hoặc bỏ qua
                      ▼
                  pha kế tiếp
```

Toàn bộ luật nằm trong
[PomodoroState.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/domain/model/PomodoroState.kt): không
coroutine, không Android, không database. Đọc file này trước khi đọc phần còn lại.

## Mẹo quan trọng: lưu mốc kết thúc

Cách dễ nghĩ tới là mỗi giây trừ đi 1. Cách đó sai ngay khi app bị đóng hoặc máy ngủ. Ở đây ta lưu
`endsAt = 14:25:00`, và lúc nào cần thì tính `endsAt - bây giờ`. App đóng bao lâu cũng vẫn đúng.

Vòng lặp 200 ms trong ViewModel **chỉ để vẽ lại màn hình**, không phải để đếm giờ. Khi màn hình tắt nó ngừng,
còn AlarmManager lo việc báo hết giờ.

## Hai cách lưu trữ

| | DataStore | Room |
|---|---|---|
| Dạng | Khóa - giá trị | Bảng SQL |
| Dùng cho | Cài đặt, trạng thái hiện tại | Danh sách, lịch sử, thống kê |
| Trong dự án | [PomodoroPreferences.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/data/local/PomodoroPreferences.kt) | [AlarmDao.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/local/AlarmDao.kt) |

Room kiểm tra câu SQL **lúc build**: gõ sai tên cột là không build được.

**Khi đổi cấu trúc bảng:** tăng `version` trong `AppDatabase` và viết migration. Quên bước này, app của người
dùng cũ sẽ crash khi cập nhật. Lược đồ từng phiên bản nằm trong `shared/schemas`, hãy commit chúng.

## Entity khác Domain model

`AlarmEntity` (hình dạng trong bảng) và `Alarm` (hình dạng trong nghiệp vụ) là hai lớp, nối bằng
[AlarmMapper.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/data/mapper/AlarmMapper.kt). SQLite không có kiểu "tập hợp các thứ
trong tuần", nên mapper nén thành một số: bit 0 là thứ Hai, bit 6 là Chủ nhật. Phần còn lại của app không phải biết chuyện này.

## `expect` / `actual`

Đôi khi mỗi nền tảng cần một bản khác. Ví dụ đơn giản nhất có sẵn trong khung:
[Platform.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/Platform.kt) khai báo `expect fun getPlatform()`, còn
`Platform.android.kt` và `Platform.ios.kt` viết phần `actual`. Dự án ưu tiên **interface + Koin** hơn vì thay được bằng bản giả khi test.

Trước: [Bài 5](05-bao-thuc-android.md) · Tiếp theo: [Bài 7: Test và bài tập](07-test-va-bai-tap.md)
