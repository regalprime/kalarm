# Bài 5: Báo thức trên Android

## Vì sao không dùng `delay(8.hours)`?

Android đóng app chạy nền để tiết kiệm pin, và CPU ngủ khi tắt màn hình. Phải nhờ hệ điều hành đánh thức
bằng **AlarmManager**.

## Chuỗi sự kiện

```
AlarmManager ─► AlarmReceiver ─► AlarmRingService ─► thông báo ─► RingingActivity
 (đúng giờ)      (vài giây)       (chuông, rung)                  (nút Tắt / Báo lại)
```

| Thành phần | Vai trò | Vì sao cần |
|---|---|---|
| [AndroidAlarmScheduler](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/AndroidAlarmScheduler.kt) | Đặt/hủy lịch | `setAlarmClock` reo đúng giờ kể cả khi máy ngủ sâu |
| [AlarmReceiver](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/AlarmReceiver.kt) | Nhận tín hiệu | Hệ thống gọi được cả khi app đã đóng |
| [AlarmRingService](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/AlarmRingService.kt) | Phát chuông | Receiver chỉ sống vài giây; foreground service sống lâu |
| [RingingActivity](../../androidApp/src/main/kotlin/com/king/kalarm/alarm/RingingActivity.kt) | Màn hình tắt chuông | Hiện đè lên màn hình khóa |
| [RescheduleReceiver](../../androidApp/src/main/kotlin/com/king/kalarm/RescheduleReceiver.kt) | Đặt lại lịch | Android **xóa hết** lịch khi khởi động lại máy |

Mọi thành phần và quyền đều phải khai báo trong
[AndroidManifest.xml](../../androidApp/src/main/AndroidManifest.xml).

## Hai kiểu hẹn giờ

Cả "sau 20 phút" và "lúc 6:30" cuối cùng đều thành **một thời điểm** (`Instant`). Hàm `nextTrigger` trong
[Alarm.kt](../../shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/domain/model/Alarm.kt) lo việc đó; phần Android
chỉ biết "reo lúc này". Phân biệt ba kiểu thời gian:

- `Instant`: một thời điểm tuyệt đối, giống nhau trên toàn thế giới.
- `LocalTime`: "6:30", chưa biết ngày nào, ở đâu.
- `Duration`: một khoảng, "20 phút".

## Các quyết định đáng chú ý

1. **Đặt lịch lần sau ngay khi vừa reo**, không đợi bấm "Tắt". Nếu app bị đóng khi đang reo, báo thức ngày mai vẫn còn.
2. **Gọi `startForeground` trước, đọc database sau.** Android bắt gọi trong vài giây, trễ là crash.
3. **Phát nhạc lỗi thì vẫn rung.** Với app báo thức, im lặng là lỗi tệ nhất.

## Giới hạn cần biết

- Người dùng bấm **Buộc dừng** (Force stop) trong Cài đặt: Android xóa lịch cho tới khi mở lại app. App nào cũng vậy.
- Sau khi khởi động lại máy, lịch được khôi phục **sau lần mở khóa đầu tiên**. Muốn sớm hơn phải dùng Direct Boot.
- Một số máy (Xiaomi, Oppo, Vivo, Huawei...) tự tắt app nền rất mạnh; hãy cho app chạy tự động trong cài đặt pin.
- Âm lượng **báo thức** bằng 0 thì không có tiếng. Đây là thanh âm lượng riêng, khác với nhạc.

## Vì sao iOS chưa có?

iOS không cho app tự phát chuông theo cách trên. Báo thức thật cần AlarmKit (iOS 26 trở lên), viết bằng Swift.
Trong [IosModule.kt](../../shared/src/iosMain/kotlin/com/king/kalarm/di/IosModule.kt), `UnsupportedAlarmScheduler` giữ chỗ;
sau này chỉ cần thay lớp đó.

Trước: [Bài 4](04-compose.md) · Tiếp theo: [Bài 6: Pomodoro](06-pomodoro-va-luu-tru.md)
