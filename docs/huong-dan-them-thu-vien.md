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

<!-- code-day-du -->
## Code đầy đủ và giải thích

Code dưới đây chép nguyên từ dự án ngày 2026-12-30. Mỗi file trả lời: What, When, Where, Why, How.

### `gradle/libs.versions.toml`

Đường dẫn: `gradle/libs.versions.toml`

- **What (là gì):** Danh mục phiên bản.
- **When (khi nào):** Khi thêm hoặc nâng thư viện.
- **Where (ở đâu):** `gradle/`.
- **Why (vì sao):** Một chỗ cho mọi phiên bản.
- **How (làm thế nào):** `[versions]`, `[libraries]`, `[plugins]`.

```toml
[versions]
# Android Studio Panda 4 (2025.3.4) chỉ hỗ trợ tới AGP 9.2 và Kotlin 2.4. Nâng Studio trước khi nâng hai dòng agp, kotlin.
agp = "9.2.1"
android-compileSdk = "37"
android-compileSdkMinor = "1"
android-minSdk = "24"
android-targetSdk = "37"
androidx-activity = "1.13.0"
androidx-lifecycle = "2.11.1"
androidx-testRunner = "1.7.0"
composeMultiplatform = "1.13.0"
kotlin = "2.4.21"
material3 = "1.13.0"
coroutines = "1.11.0"
datastore = "1.3.0"
datetime = "0.8.0"
koin = "4.2.2"
ksp = "2.3.16"
room = "2.8.5"
sqlite = "2.6.2"

[libraries]
androidx-lifecycle-viewmodelCompose = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "androidx-lifecycle" }
androidx-lifecycle-runtimeCompose = { module = "androidx.lifecycle:lifecycle-runtime-compose", version.ref = "androidx-lifecycle" }
compose-runtime = { module = "org.jetbrains.compose.runtime:runtime", version.ref = "composeMultiplatform" }
compose-foundation = { module = "org.jetbrains.compose.foundation:foundation", version.ref = "composeMultiplatform" }
compose-material3 = { module = "org.jetbrains.compose.material3:material3", version.ref = "material3" }
compose-ui = { module = "org.jetbrains.compose.ui:ui", version.ref = "composeMultiplatform" }
compose-components-resources = { module = "org.jetbrains.compose.components:components-resources", version.ref = "composeMultiplatform" }
compose-uiToolingPreview = { module = "org.jetbrains.compose.ui:ui-tooling-preview", version.ref = "composeMultiplatform" }
androidx-testRunner = { module = "androidx.test:runner", version.ref = "androidx-testRunner" }
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "androidx-activity" }
compose-uiTooling = { module = "org.jetbrains.compose.ui:ui-tooling", version.ref = "composeMultiplatform" }
kotlin-test = { module = "org.jetbrains.kotlin:kotlin-test", version.ref = "kotlin" }
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
kotlinx-datetime = { module = "org.jetbrains.kotlinx:kotlinx-datetime", version.ref = "datetime" }
koin-core = { module = "io.insert-koin:koin-core", version.ref = "koin" }
koin-android = { module = "io.insert-koin:koin-android", version.ref = "koin" }
koin-compose-viewmodel = { module = "io.insert-koin:koin-compose-viewmodel", version.ref = "koin" }
androidx-datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }
androidx-room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
androidx-room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }
androidx-sqlite-bundled = { module = "androidx.sqlite:sqlite-bundled", version.ref = "sqlite" }

[plugins]
androidApplication = { id = "com.android.application", version.ref = "agp" }
androidMultiplatformLibrary = { id = "com.android.kotlin.multiplatform.library", version.ref = "agp" }
composeMultiplatform = { id = "org.jetbrains.compose", version.ref = "composeMultiplatform" }
composeCompiler = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlinMultiplatform = { id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
room = { id = "androidx.room", version.ref = "room" }
```

### `shared/build.gradle.kts`

Đường dẫn: `shared/build.gradle.kts`

- **What (là gì):** Cấu hình module dùng chung.
- **When (khi nào):** Sync và build.
- **Where (ở đâu):** `shared`.
- **Why (vì sao):** Quyết định thư viện nào vào nền tảng nào.
- **How (làm thế nào):** `sourceSets`; KSP cho Room.

```kotlin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    compilerOptions {
        // Room cần "expect object"; tính năng này còn gắn nhãn Beta nên trình biên dịch cảnh báo.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    android {
        namespace = "com.king.kalarm.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            // "api": module androidApp cũng nhìn thấy các thư viện này vì chúng
            // xuất hiện trong khai báo public của shared (Flow, LocalTime, Module...).
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
            api(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
            api(libs.androidx.datastore.preferences)
            api(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)
            implementation(compose.materialIconsExtended)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

// Room lưu lược đồ từng phiên bản database ở đây để viết và kiểm tra migration.
room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
    // KSP sinh code Room riêng cho từng nền tảng.
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
```

## Nâng lên chuẩn enterprise

**Quy tắc thêm thư viện trong nhóm.** Ghim phiên bản trong `libs.versions.toml` (không dùng `+`); mỗi lần nâng một thư viện một PR; build cả Android và iOS trước khi gộp.
