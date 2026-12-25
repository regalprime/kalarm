# Kalarm: thiết kế

**Mục đích:** app mẫu chạy được để người chưa biết Kotlin đọc và học, theo cách tổ chức code của dự án thật.

## Phạm vi
- **Pomodoro** (Android + iOS): chỉnh thời lượng tập trung / nghỉ ngắn / nghỉ dài / số phiên; bắt đầu, tạm dừng, bỏ qua, đặt lại; tự chạy phiên kế; thống kê hôm nay.
- **Báo thức** (chỉ Android): "dậy sau X phút" hoặc "dậy lúc HH:mm" có lặp theo thứ; chuông, rung, báo lại 5 phút; khôi phục sau khi khởi động lại máy.
- **Không làm:** báo thức iOS, đăng nhập, đồng bộ, chọn nhạc chuông.

## Các hướng đã cân nhắc
1. Android thuần: dễ học nhất, nhưng bỏ khung có sẵn.
2. **Đã chọn:** dùng khung Kotlin Multiplatform, chia sẻ logic và UI, báo thức chỉ chạy trên Android.
3. Cả hai nền tảng ngay: nhiều code và cần thêm Swift (AlarmKit).

## Quyết định kỹ thuật
- Chia theo tính năng, mỗi tính năng có `domain`, `data`, `presentation`. `domain` không phụ thuộc framework UI hay hệ điều hành.
- `domain` khai báo interface (`AlarmScheduler`, `PomodoroReminder`); `androidApp` hiện thực bằng AlarmManager, Service, Notification.
- Koin (DI), Room (báo thức, lịch sử tập trung), DataStore (cài đặt và trạng thái Pomodoro).
- Pomodoro lưu **mốc kết thúc**, không đếm lùi từng giây, nên vẫn đúng khi app bị đóng.
- Báo thức dùng `setAlarmClock`; khi reo thì chạy foreground service.
