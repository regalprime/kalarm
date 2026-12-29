# Hướng dẫn build Kalarm

Mọi lệnh chạy ở thư mục gốc của dự án. Cách chạy và debug trong Android Studio:
[hướng dẫn thực hành](huong-dan-thuc-hanh.md).

## 1. Chuẩn bị (một lần)

- Android Studio (dự án dùng AGP 9.2.1, Kotlin 2.4.21).
- Android SDK 37.1: Studio tự hỏi tải khi Sync.
- Máy chạy Android 7.0 trở lên (`minSdk 24`).

Chạy `./gradlew` từ Terminal mà báo `Unable to locate a Java Runtime` thì trỏ vào Java đi kèm Studio:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

Muốn khỏi gõ lại, thêm dòng đó vào `~/.zshrc`. Terminal trong Android Studio thường không cần.

## 2. Build bản nào?

| Bản | Dùng khi | Flutter tương đương |
|---|---|---|
| Debug APK | đang phát triển, gửi người thử nhanh | `flutter build apk --debug` |
| Release APK | cài thẳng lên máy, chia sẻ file | `flutter build apk` |
| Release AAB | đưa lên Google Play | `flutter build appbundle` |

APK cài được lên máy. AAB thì không: Google Play dùng nó để tạo APK riêng cho từng máy.

## 3. Debug APK

```bash
./gradlew :androidApp:assembleDebug
```

File: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`

## 4. Cài lên điện thoại

Bật **Developer options** → **USB debugging**, cắm cáp, chấp nhận hộp hỏi trên máy.
Máy Xiaomi cần bật thêm **Install via USB**.

```bash
adb devices
```

```bash
./gradlew :androidApp:installDebug
```

Lệnh trên cài vào **mọi** máy đang nối, kể cả máy ảo. Muốn chỉ định một máy, dùng mã lấy từ `adb devices`:

```bash
adb -s MA_MAY install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

Không có lệnh `adb` thì dùng `~/Library/Android/sdk/platform-tools/adb`.

## 5. Bản release

Release phải được **ký** bằng khóa của bạn mới cài hoặc đăng được.

### Cách dễ nhất: trong Android Studio

1. **Build → Generate Signed App Bundle or APK**.
2. Chọn **APK** hoặc **Android App Bundle**.
3. **Create new...** để tạo khóa (lần đầu), tự đặt mật khẩu.
4. Chọn **release** → **Create**. Studio báo đường dẫn file khi xong.

**Giữ file khóa (`.jks`) và mật khẩu cẩn thận, có bản sao lưu.** Mất khóa thì không cập nhật được app đã phát hành
theo cách thông thường. Không commit lên git: `.gitignore` của dự án đã chặn `*.jks`, `*.keystore`.

### Bằng dòng lệnh (chưa ký)

```bash
./gradlew :androidApp:assembleRelease :androidApp:bundleRelease
```

- `androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk`
- `androidApp/build/outputs/bundle/release/androidApp-release.aab`

Hai file này dùng để kiểm tra build. APK `unsigned` không cài được.

## 6. Trước mỗi lần phát hành

Trong `androidApp/build.gradle.kts`:

```kotlin
versionCode = 2          // Play bắt buộc tăng mỗi lần tải lên
versionName = "1.1"      // số người dùng nhìn thấy
```

Chạy test:

```bash
./gradlew :shared:testAndroidHostTest
```

Cài bản release đã ký lên máy thật và thử: đặt báo thức, khóa màn hình, chờ chuông; chạy hết một phiên Pomodoro.

`applicationId` (`com.king.kalarm`) không đổi được sau khi đã đưa lên Play.

**Thu nhỏ app:** hiện `isMinifyEnabled = false`. Các công ty thường bật (R8) để app nhỏ hơn và khó đọc ngược.
Bật lên thì phải thử lại toàn bộ bản release, vì R8 có thể xóa nhầm code.

## 7. iOS

Cần máy Mac có Xcode.

1. Mở `iosApp/iosApp.xcodeproj` bằng Xcode.
2. Chọn một iPhone Simulator, bấm **Run** (`⌘R`).

Chạy trên iPhone thật: điền `TEAM_ID` trong `iosApp/Configuration/Config.xcconfig`, hoặc chọn Team ở
**Signing & Capabilities**. Trên iOS, báo thức chưa hoạt động.

## 8. Lỗi hay gặp

| Lỗi | Cách xử lý |
|---|---|
| `Unable to locate a Java Runtime` | đặt `JAVA_HOME` (mục 1) |
| `SDK location not found` | mở dự án bằng Studio một lần để nó tạo `local.properties` |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | máy đang có bản ký bằng khóa khác; gỡ app cũ rồi cài (**mất dữ liệu app**) |
| `INSTALL_FAILED_USER_RESTRICTED` | bật **Install via USB** (Xiaomi) |
| Vừa đổi Gradle mà IDE vẫn đỏ | **Sync Project with Gradle Files** |
| Build lỗi lạ, không rõ lý do | `./gradlew clean` rồi build lại |
