# Thêm thư viện (giống pub.dev và pubspec.yaml)

Được. Android/Kotlin dùng **Gradle** để tải thư viện.

| Flutter | Ở đây |
|---|---|
| pub.dev | [Maven Central](https://central.sonatype.com) và [Google Maven](https://maven.google.com) |
| `pubspec.yaml` | `gradle/libs.versions.toml` + `build.gradle.kts` |
| `dependencies` | `implementation(...)` |
| `dev_dependencies` | `commonTest.dependencies`, `debugImplementation` |
| `flutter pub get` | **Sync Project with Gradle Files** |
| `flutter pub deps` | `./gradlew :shared:dependencies` |
| `flutter pub outdated` | Studio tô vàng dòng phiên bản cũ |

## 1. Tìm thư viện ở đâu

- [klibs.io](https://klibs.io): tìm thư viện **đa nền tảng** (chạy cả Android và iOS).
- [Maven Central](https://central.sonatype.com): kho chính.
- GitHub của thư viện: phần README ghi dòng cần thêm.

**Quan trọng nhất:** code trong `shared/commonMain` chỉ dùng được thư viện **đa nền tảng (KMP)**.
Thư viện chỉ cho Android (Retrofit, Glide, Hilt) thì chỉ thêm được vào `androidMain` hoặc `androidApp`.

Một thư viện thường được định danh bằng ba phần:

```
io.coil-kt.coil3 : coil-compose : 3.6.3
   group              tên          phiên bản
```

## 2. Thêm vào đâu

Hai bước, ví dụ thêm **Coil** (tải ảnh, giống `cached_network_image`).

### Bước 1: khai báo trong `gradle/libs.versions.toml`

Đây là "danh mục" phiên bản chung cho cả dự án.

```toml
[versions]
coil = "3.6.3"

[libraries]
coil-compose = { module = "io.coil-kt.coil3:coil-compose", version.ref = "coil" }
coil-network-ktor = { module = "io.coil-kt.coil3:coil-network-ktor3", version.ref = "coil" }
ktor-client-okhttp = { module = "io.ktor:ktor-client-okhttp", version = "3.6.3" }
ktor-client-darwin = { module = "io.ktor:ktor-client-darwin", version = "3.6.3" }
```

Thêm vào các mục `[versions]`, `[libraries]` **đã có**, không tạo mục mới trùng tên.

### Bước 2: dùng trong `build.gradle.kts` của module cần nó

`shared/build.gradle.kts`, bên trong `sourceSets`:

```kotlin
commonMain.dependencies {
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor)     // cần để tải ảnh từ mạng
}
androidMain.dependencies {
    implementation(libs.ktor.client.okhttp)
}
iosMain.dependencies {                         // chưa có khối này thì thêm mới
    implementation(libs.ktor.client.darwin)
}
```

Dấu `-` trong toml thành dấu `.` trong Kotlin: `coil-compose` → `libs.coil.compose`.

| Code cần thư viện nằm ở | Thêm vào |
|---|---|
| `shared/commonMain` | `commonMain.dependencies` |
| chỉ phần Android của shared | `androidMain.dependencies` |
| chỉ phần iOS | `iosMain.dependencies` |
| test | `commonTest.dependencies` |
| `androidApp` | khối `dependencies` trong `androidApp/build.gradle.kts` |

### Bước 3: Sync

Bấm **Sync Now** (thanh hiện ở đầu file) hoặc **File → Sync Project with Gradle Files**.

## 3. Dùng

Tải ảnh qua mạng cần quyền trong `androidApp/src/main/AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

```kotlin
import coil3.compose.AsyncImage

AsyncImage(
    model = "https://example.com/anh.png",   // địa chỉ ảnh của bạn
    contentDescription = "Ảnh minh họa",
)
```

## 4. Bẫy hay gặp: phiên bản mới nhất chưa chắc dùng được

Khi thử trên dự án này, **Coil 3.7.0 (mới nhất) build iOS bị lỗi**:

```
Incompatible ABI version 2.5.0 ...
The current Kotlin compiler can consume libraries having ABI version <= 2.4.0
Unresolved reference 'coil3'
```

Nghĩa là thư viện được build bằng Kotlin mới hơn bản 2.4.21 của dự án. **Lùi xuống 3.6.3 thì được.**

Gặp `Unresolved reference` dù đã thêm đúng thì tìm dòng `ABI version` hoặc `metadata version` trong log build.
Đừng vội nâng Kotlin: Android Studio bạn đang dùng giới hạn Kotlin 2.4 và AGP 9.2.

Lỗi khác:

| Lỗi | Nguyên nhân |
|---|---|
| `Could not find ...` | sai tên hoặc phiên bản, hoặc thư viện nằm ở kho chưa khai báo |
| Android chạy, iOS lỗi | thư viện không hỗ trợ iOS |
| Cần thêm kho (ví dụ JitPack) | khai báo trong `settings.gradle.kts`, mục `dependencyResolutionManagement` |

Một số thư viện cần thêm **plugin** (như Room cần KSP): khai báo ở `[plugins]` trong toml và khối `plugins { }`.
README của thư viện sẽ ghi.

## 5. Trước khi thêm một thư viện

- Kotlin hoặc Compose đã làm được chưa?
- Còn được cập nhật không? Có hỗ trợ iOS không?
- Giấy phép có cho dùng không (Apache 2.0, MIT thường ổn)?

**Gỡ thư viện:** xóa dòng `implementation` và dòng trong toml, rồi Sync.
