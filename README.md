# Kalarm

App mẫu để học Kotlin: **Pomodoro** (Android, iOS) và **báo thức cho giấc ngủ ngắn** (Android).

## Bắt đầu học

Đọc theo thứ tự, mỗi bài đều trỏ tới code thật trong dự án:

1. [Kotlin cơ bản](docs/bai-hoc/01-kotlin-co-ban.md)
2. [Kiến trúc của dự án](docs/bai-hoc/02-kien-truc.md)
3. [Coroutine và Flow](docs/bai-hoc/03-coroutine-va-flow.md)
4. [Giao diện với Compose](docs/bai-hoc/04-compose.md)
5. [Báo thức trên Android](docs/bai-hoc/05-bao-thuc-android.md)
6. [Pomodoro và lưu trữ](docs/bai-hoc/06-pomodoro-va-luu-tru.md)
7. [Test và bài tập](docs/bai-hoc/07-test-va-bai-tap.md)

## Bản đồ code

```
shared/src/commonMain/kotlin/com/king/kalarm/
├── App.kt              khung giao diện, 2 tab
├── core/               thời gian, database, theme dùng chung
├── di/                 lắp ráp các lớp bằng Koin
├── alarm/              domain (luật) · data (Room) · presentation (màn hình)
└── pomodoro/           domain (luật) · data (DataStore, Room) · presentation (màn hình)
androidApp/             AlarmManager, Service đổ chuông, thông báo, quyền
```

Chạy app: mở thư mục này bằng Android Studio, chọn `androidApp` rồi bấm Run.
Cách sửa code, sửa UI và debug: [Hướng dẫn thực hành](docs/huong-dan-thuc-hanh.md).

---

This is a Kotlin Multiplatform project targeting Android, iOS.

* [/iosApp](./iosApp/iosApp) contains an iOS application. Even if you’re sharing your UI with Compose Multiplatform,
  you need this entry point for your iOS app. This is also where you should add SwiftUI code for your project.

* [/shared](./shared/src) is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - [commonMain](./shared/src/commonMain/kotlin) is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    the [iosMain](./shared/src/iosMain/kotlin) folder would be the right place for such calls.
    Similarly, if you want to edit the Desktop (JVM) specific part, the [jvmMain](./shared/src/jvmMain/kotlin)
    folder is the appropriate location.

### Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :androidApp:assembleDebug`
- iOS app: open the [/iosApp](./iosApp) directory in Xcode and run it from there.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :shared:testAndroidHostTest`
- iOS tests: `./gradlew :shared:iosSimulatorArm64Test`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html)…
