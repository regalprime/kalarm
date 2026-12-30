# Đa ngôn ngữ (Anh + Việt), có chọn ngôn ngữ trong app

## Phạm vi lần này
Chỉ Android. iOS chỉ có phần tối thiểu để còn biên dịch; các mục iOS bên dưới để làm sau.

## Mục tiêu
Người dùng chọn "Theo hệ thống", "English" hoặc "Tiếng Việt" ngay trong app; lựa chọn áp dụng cho cả thông báo, và thêm ngôn ngữ mới chỉ cần thêm file dịch.

Không làm: nền tảng dịch (Crowdin, Weblate), ngôn ngữ viết từ phải sang trái.

## Các cách đã cân nhắc
- **A. Theo hệ thống:** ít code nhất. Android 12 trở xuống chỉ theo ngôn ngữ của máy.
- **B. A + nút chọn trong app (đã chọn):** đổi được trên máy cũ, nhưng phải lưu lựa chọn và xử lý riêng từng nền tảng.
- **C. A + nền tảng dịch:** chỉ đáng khi có nhiều ngôn ngữ hoặc có người dịch riêng.

## Thiết kế
1. **File chuỗi:** `values/` là tiếng Anh (mặc định), `values-vi/` là tiếng Việt. Áp dụng cho cả `shared/.../composeResources` và `androidApp/src/main/res`.
2. **Số nhiều:** chuỗi có số lượng chuyển sang `<plurals>` + `pluralStringResource`. Câu có hai số lượng (`today_stats`, `history_summary`, `rings_in_hours`) ghép từ hai plurals qua một chuỗi mẫu `%1$s · %2$s`.
3. **Phần thưởng vòng quay:** 8 tên trong `RewardsScreen.kt` chuyển vào file chuỗi. `WheelPrize.name` vẫn là `String`.
4. **Ngày, giờ:** một hàm `expect/actual` dùng bộ định dạng của Android và iOS, thay các `toText()` trong `AlarmScreen.kt` và `FocusTrackingScreen.kt`. Giờ theo cài đặt 12h/24h của máy. Đếm ngược `mm:ss` giữ nguyên.
5. **Android:** bật `generateLocaleConfig`, thêm `res/resources.properties` (`unqualifiedResLocale=en-US`). Tạo lại kênh thông báo khi cấu hình đổi để tên kênh đổi theo.
6. **iOS:** thêm `CFBundleLocalizations` (`en`, `vi`) vào `Info.plist`, thêm `vi` vào `knownRegions`.

## Chọn ngôn ngữ trong app
- **Vị trí:** tab Profile (hoàn thiện mục `Profile` đang viết dở trong `App.kt`), một nhóm ba lựa chọn. Mặc định là "Theo hệ thống".
- **Lưu và áp dụng**, sau một `expect/actual` đọc và ghi mã ngôn ngữ (`null` = theo hệ thống):
  - Android 13+: `LocaleManager` của hệ thống. Đồng bộ với cài đặt máy, thông báo tự đổi theo.
  - Android 12 trở xuống: `SharedPreferences`; service tạo thông báo dùng `createConfigurationContext` theo ngôn ngữ đã chọn.
  - iOS: khóa riêng trong `NSUserDefaults`, đồng thời ghi `AppleLanguages`.
- **Vẽ lại giao diện:** theo cách tạm của JetBrains (`LocalAppLocale` + `AppEnvironment`, [tài liệu](https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html)) vì Compose chưa có API chung (CMP-4197). Bọc cả `App()` và màn hình báo thức reo.
- **Không thêm thư viện.** Đã loại `AppCompatDelegate` vì cần thêm appcompat và trên máy cũ không áp dụng cho service.
- **Rủi ro:** tài liệu không nói iOS đổi ngay hay phải mở lại app. Sẽ thử trên simulator; chuỗi của hệ thống có thể chỉ đổi sau khi mở lại.

## Kiểm tra
- Test so khóa và tham số giữa `values` và `values-vi`, cho cả hai module. Thiếu bản dịch thì test fail.
- Build Android và iOS; đổi ngôn ngữ trong app, đóng mở lại, kiểm tra thông báo (gồm một máy Android 12 trở xuống).
