# Hướng dẫn thực hành: chạy, sửa, debug, làm UI

> Thư mục đã được chia lại (ui, domain, data). Đường dẫn trong bài này có thể là bản cũ; xem [cấu trúc hiện tại](kien-truc-android.md#2-cấu-trúc-thư-mục).

File này trả lời "làm thế nào". Muốn hiểu "vì sao", đọc các [bài học](../README.md#bắt-đầu-học).

- [1. Chạy app](#1-chạy-app)
- [2. Muốn sửa X thì mở file nào?](#2-muốn-sửa-x-thì-mở-file-nào)
- [3. Sửa xong thì làm gì để thấy kết quả?](#3-sửa-xong-thì-làm-gì-để-thấy-kết-quả)
- [4. Sửa UI](#4-sửa-ui)
- [5. Ví dụ trọn vẹn: thêm một nút mới](#5-ví-dụ-trọn-vẹn-thêm-một-nút-mới)
- [6. Debug](#6-debug)
- [7. Lỗi hay gặp](#7-lỗi-hay-gặp)
- [8. Bảng tra nhanh](#8-bảng-tra-nhanh)

---

## 1. Chạy app

### Lần đầu

1. Android Studio → **Open** → chọn thư mục `kalarm` (thư mục gốc, không phải `androidApp`).
2. Chờ thanh tiến trình ở góc dưới chạy xong. Đây là lúc Gradle tải thư viện, lần đầu có thể lâu.
3. Chọn thiết bị ở thanh trên cùng:
   - **Máy ảo:** Device Manager → **+** → Create Virtual Device.
   - **Điện thoại thật:** bật *Tùy chọn nhà phát triển* → *Gỡ lỗi USB*, cắm cáp, bấm Cho phép trên điện thoại.
     Máy Xiaomi thường cần bật thêm *Cài đặt qua USB*.
4. Ô cấu hình bên cạnh chọn **androidApp**.
5. Bấm ▶ **Run** (`⌃R`).

Lần đầu mở app, hãy cho phép **thông báo**. Nếu máy hỏi quyền **báo thức chính xác** thì cũng cho phép, nếu không chuông sẽ không reo đúng giờ.

### Chạy bằng terminal

Mỗi cửa sổ terminal mới cần trỏ tới Java có sẵn trong Studio một lần:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

| Việc | Lệnh |
|---|---|
| Build file APK | `./gradlew :androidApp:assembleDebug` |
| Build và cài vào máy đang cắm | `./gradlew :androidApp:installDebug` |
| Chạy test | `./gradlew :shared:testAndroidHostTest` |
| Xóa kết quả build | `./gradlew clean` |

APK nằm ở `androidApp/build/outputs/apk/debug/`. `installDebug` cài vào **mọi** thiết bị đang kết nối.

---

## 2. Muốn sửa X thì mở file nào?

Có hai module, và phần lớn thời gian bạn chỉ làm việc trong `shared`:

- **`shared`**: giao diện và logic, dùng chung cho Android và iOS.
- **`androidApp`**: những thứ chỉ Android có, như đổ chuông, thông báo, quyền.

Đường dẫn dưới đây tính từ `shared/src/commonMain/kotlin/com/king/kalarm/`, trừ khi ghi khác.

### Giao diện

| Muốn sửa | Mở file |
|---|---|
| Màu sắc toàn app | `core/ui/KalarmTheme.kt` |
| Thanh tab bên dưới, thêm tab | `App.kt` |
| Màn hình Pomodoro | `pomodoro/ui/PomodoroScreen.kt` |
| Hộp cài đặt Pomodoro | `pomodoro/ui/component/PomodoroSettingsDialog.kt` |
| Danh sách báo thức | `alarm/ui/AlarmScreen.kt` |
| Form thêm/sửa báo thức | `alarm/ui/component/AlarmEditorSheet.kt` |
| Màn hình lúc chuông reo | `alarm/ui/RingingScreen.kt` |
| Chữ trên giao diện | `shared/src/commonMain/composeResources/values/strings.xml` |
| Icon trong app | `shared/src/commonMain/composeResources/drawable/` |
| Tên app, chữ trong **thông báo** | `androidApp/src/main/res/values/strings.xml` |
| Icon app ngoài màn hình chính | `androidApp/src/main/res/mipmap-*` và `ic_launcher_*` trong `drawable*` |

### Con số và luật

| Muốn sửa | Tìm | Trong file |
|---|---|---|
| Thời gian Pomodoro mặc định (25/5/15) | `PomodoroSettings` | `pomodoro/domain/PomodoroState.kt` |
| Giới hạn số phút được nhập | `MINUTES_RANGE` | `pomodoro/domain/PomodoroState.kt` |
| Các nút chọn nhanh 10, 15, 20… phút | `NAP_PRESETS` | `alarm/ui/component/AlarmEditorSheet.kt` |
| Thời gian báo lại (5 phút) | `SNOOZE_DURATION` | `alarm/domain/AlarmUseCases.kt` |
| Cách tính lần reo kế tiếp | `nextTrigger` | `alarm/domain/Alarm.kt` |

> Đổi thời gian mặc định mà app vẫn hiện số cũ? Vì bạn đã từng bấm Lưu trong Cài đặt, app ưu tiên số đã lưu.
> [Xóa dữ liệu app](#xóa-dữ-liệu-app) để thấy số mới.

### Phần riêng của Android

Tính từ `androidApp/src/main/kotlin/com/king/kalarm/`:

| Muốn sửa | Mở file |
|---|---|
| Âm thanh, rung khi reo | `alarm/AlarmRingService.kt` |
| Đặt lịch với hệ thống | `alarm/AndroidAlarmScheduler.kt` |
| Thông báo Pomodoro | `pomodoro/AndroidPomodoroReminder.kt` |
| Xin quyền khi mở app | `MainActivity.kt` |
| Khai báo quyền | `androidApp/src/main/AndroidManifest.xml` |

### Thư viện

Khai báo phiên bản ở `gradle/libs.versions.toml`, rồi thêm dòng `implementation(libs....)` vào `shared/build.gradle.kts`, sau đó **Sync**.
Đừng tự nâng `agp` và `kotlin`: bản Android Studio hiện tại không đọc được bản mới hơn (lý do ghi ngay trong file toml).

### Tìm nhanh, khỏi nhớ đường dẫn

- `⇧⇧` (nhấn Shift hai lần): tìm mọi thứ theo tên.
- `⇧⌘F`: tìm chữ trong toàn dự án. Thấy chữ "Bỏ qua" trên màn hình thì tìm nó → ra khóa `skip` → tìm `Res.string.skip` → ra đúng nút.
- `⌘B` hoặc `⌘`+click: nhảy tới nơi định nghĩa.
- `⌥F7`: xem hàm này được gọi ở đâu.

---

## 3. Sửa xong thì làm gì để thấy kết quả?

| Bạn sửa | Cần làm |
|---|---|
| File `.kt`, `strings.xml`, icon | Bấm ▶ Run lại |
| `*.gradle.kts`, `libs.versions.toml` | **Sync** (biểu tượng con voi), rồi Run |
| Thêm khóa mới vào `strings.xml` mà code báo đỏ | **Build → Make Project** (`⌘F9`) để sinh lại `Res.string...` |
| Chỉ sửa cách vẽ một hàm có `@Preview` | Nhìn khung Preview, chưa cần chạy app |

**Có hot reload như Flutter không?** Thứ gần giống nhất là **Live Edit** (Settings → tìm "Live Edit"): sửa hàm `@Composable` thì app đang chạy tự cập nhật.
Nó hạn chế hơn hot reload, và UI ở đây nằm trong module dùng chung nên có thể không ăn. Khi đó cứ bấm Run lại, các lần build sau nhanh hơn lần đầu nhiều.

---

## 4. Sửa UI

### Có kéo thả được không?

**Không.** Giao diện viết bằng Jetpack Compose, tức là **viết bằng code Kotlin**, giống Flutter viết widget bằng Dart.
Trình kéo thả (Layout Editor) của Android Studio chỉ dùng cho kiểu cũ viết bằng XML, và dự án này không dùng kiểu đó.

Bù lại bạn có **Preview** (xem trước) và **Layout Inspector** (soi app đang chạy).

### Xem trước bằng Preview

1. Mở `PomodoroScreen.kt`, `AlarmScreen.kt` hoặc `RingingScreen.kt`. Ba file này đã có sẵn `@Preview` ở cuối.
2. Bấm **Split** ở góc trên bên phải khung soạn thảo: trái là code, phải là hình.
3. Nếu khung hình trống, bấm **Build & Refresh**.
4. Bấm vào một thành phần trong hình để nhảy tới dòng code vẽ ra nó.

Một hàm có thể có nhiều bản xem trước. Ví dụ thay `@Preview` ở cuối `PomodoroScreen.kt` bằng:

```kotlin
@Preview(name = "Sáng", showBackground = true)
@Preview(name = "Tối", showBackground = true, uiMode = AndroidUiModes.UI_MODE_NIGHT_YES)
@Preview(name = "Chữ to", showBackground = true, fontScale = 1.5f)
```

Cần thêm `import androidx.compose.ui.tooling.preview.AndroidUiModes`. Tên nào báo đỏ thì đặt con trỏ vào đó và bấm `⌥↩`, Studio tự thêm import.

> Chỉ xem trước được hàm nhận dữ liệu qua tham số, như `PomodoroContent`. `PomodoroScreen` cần ViewModel thật nên không xem trước được.
> Vì vậy mỗi màn hình được tách làm hai hàm.

### Từ Flutter sang Compose

| Flutter | Compose |
|---|---|
| `Column` / `Row` / `Stack` | `Column` / `Row` / `Box` |
| `ListView.builder` | `LazyColumn` |
| `Padding(padding: EdgeInsets.all(16))` | `Modifier.padding(16.dp)` |
| `SizedBox(width: double.infinity)` | `Modifier.fillMaxWidth()` |
| `Expanded` | `Modifier.weight(1f)` |
| `SizedBox(height: 12)` giữa các phần tử | `Arrangement.spacedBy(12.dp)` hoặc `Spacer` |
| `ElevatedButton` / `OutlinedButton` | `Button` / `OutlinedButton` |
| `setState` | `var x by remember { mutableStateOf(...) }` |
| `Theme.of(context)` | `MaterialTheme` |

### Các kiểu sửa thường gặp

**Đổi màu.** Trong `KalarmTheme.kt`, sửa cả bản sáng và bản tối. Mã màu là `0xFF` + mã hex:

```kotlin
private val LightColors = lightColorScheme(primary = Color(0xFF1565C0), secondary = Color(0xFF2E6B5E))
```

Trong màn hình, dùng `MaterialTheme.colorScheme.primary` thay vì viết mã màu trực tiếp, để chế độ tối vẫn đúng.

**Đổi kích thước, khoảng cách.** Vòng tròn đồng hồ nằm trong `PomodoroContent`:

```kotlin
modifier = Modifier.size(280.dp),   // đường kính
strokeWidth = 10.dp,                // độ dày nét
```

Khoảng cách giữa các phần là `verticalArrangement = Arrangement.spacedBy(24.dp)`.

**Đổi cỡ chữ.** Chọn cỡ có sẵn: `style = MaterialTheme.typography.displayLarge`. Từ lớn đến nhỏ: `display` → `headline` → `title` → `body` → `label`, mỗi nhóm có `Large`, `Medium`, `Small`.

**Đổi vị trí.** Thứ tự trên màn hình chính là thứ tự dòng code trong `Column`/`Row`. Muốn đưa nút lên trên thì chuyển đoạn code lên trên.

**Đổi chữ.** Sửa trong `strings.xml`. Giữ nguyên `%1$d`, `%2$d`: đó là chỗ điền số.

**Thêm icon.** Đặt file vector XML vào `composeResources/drawable/`, ví dụ `ic_star.xml`, bấm `⌘F9`, rồi dùng:

```kotlin
Icon(painterResource(Res.drawable.ic_star), contentDescription = "Yêu thích")
```

Icon tạo từ **New → Vector Asset** thường có dòng `android:tint="?attr/colorControlNormal"`. Hãy xóa dòng đó, vì tài nguyên dùng chung không hiểu `?attr/...`.

---

## 5. Ví dụ trọn vẹn: thêm một nút mới

Thêm nút **"Làm lại chu kỳ"** cho Pomodoro: về phiên tập trung đầu tiên, đếm lại từ 0. (Nút "Đặt lại" có sẵn chỉ đặt lại đồng hồ, giữ nguyên số phiên đã xong.)

Mọi tính năng đều đi theo cùng một đường, **từ trong ra ngoài**:

```
luật (domain) → test → controller → ViewModel → chữ → giao diện
```

**Bước 1. Luật** trong `pomodoro/domain/PomodoroState.kt`, ngay dưới hàm `reset()`:

```kotlin
/** Về phiên tập trung đầu tiên, đếm lại từ 0. */
fun restartCycle(): PomodoroState = PomodoroState()
```

**Bước 2. Test** trong `shared/src/commonTest/kotlin/com/king/kalarm/pomodoro/PomodoroStateTest.kt`, bên trong lớp:

```kotlin
@Test
fun `lam lai chu ky thi ve phien dau tien`() {
    val state = PomodoroState(PomodoroPhase.ShortBreak, completedFocus = 1).start(now, settings)
    assertEquals(PomodoroState(), state.restartCycle())
}
```

Chạy `./gradlew :shared:testAndroidHostTest`, hoặc bấm ▶ cạnh hàm test.

**Bước 3. Controller** trong `pomodoro/domain/PomodoroController.kt`, dưới `reset()`. Hàm `change` lo việc lưu và cập nhật lịch nhắc:

```kotlin
suspend fun restartCycle() = change { state, _ -> state.restartCycle() }
```

**Bước 4. ViewModel** trong `pomodoro/ui/PomodoroViewModel.kt`:

```kotlin
fun onRestartCycleClick() {
    viewModelScope.launch { controller.restartCycle() }
}
```

**Bước 5. Chữ** trong `composeResources/values/strings.xml` của `shared`, rồi bấm `⌘F9`:

```xml
<string name="restart_cycle">Làm lại chu kỳ</string>
```

**Bước 6. Giao diện** trong `PomodoroScreen.kt`, sửa bốn chỗ:

```kotlin
// a) Trong PomodoroScreen, chỗ gọi PomodoroContent(...): nối nút với ViewModel
onRestartCycle = viewModel::onRestartCycleClick,

// b) Thêm tham số cho hàm PomodoroContent
onRestartCycle: () -> Unit,

// c) Trong PomodoroContent, ngay trên dòng Text(... today_stats ...): vẽ nút
TextButton(onClick = onRestartCycle) { Text(stringResource(Res.string.restart_cycle)) }

// d) Trong PomodoroContentPreview ở cuối file
onRestartCycle = {},
```

Thêm import cho `TextButton` và `restart_cycle` bằng `⌥↩`, rồi bấm Run.

**Không phải lúc nào cũng cần đủ 6 bước:**

- Chỉ đổi cách nhìn → chỉ bước 6.
- Chỉ đổi luật hoặc con số → bước 1 và 2.
- Lưu thêm **cài đặt** Pomodoro → thêm vào `PomodoroSettings` và `pomodoro/data/PomodoroPreferences.kt`.
- Thêm **cột vào bảng** (`AlarmEntity`, `FocusSessionEntity`) → phải tăng `version` trong `core/data/AppDatabase.kt` và viết migration, nếu không app crash trên máy đã cài bản cũ.

---

## 6. Debug

### Đọc lỗi trong Logcat

App bị văng thì mở tab **Logcat** ở cạnh dưới và gõ vào ô lọc:

```
package:mine level:error
```

Tìm dòng `FATAL EXCEPTION`, rồi tìm dòng màu xanh đầu tiên có `com.king.kalarm`. Bấm vào đó để tới đúng dòng code lỗi. Nếu có `Caused by:`, dòng `Caused by:` cuối cùng thường là nguyên nhân gốc.

### In ra để xem

Trong `shared`, dùng `println`. Logcat hiện nó dưới tag `System.out`:

```kotlin
println("KALARM timer=$timer now=$now")
```

Lọc bằng `package:mine KALARM`. Trong `androidApp` có thể dùng `Log.d("KALARM", "...")`. Xong việc nhớ xóa đi.

### Dừng tại một dòng (breakpoint)

1. Bấm vào lề trái cạnh số dòng, hiện chấm đỏ.
2. Bấm biểu tượng con bọ 🐞 **Debug** (`⌃D`) thay vì Run. App đang chạy sẵn thì dùng **Run → Attach Debugger to Android Process**.
3. Thao tác trên app. Tới dòng đó, app dừng lại và Studio hiện giá trị các biến.

| Phím | Tác dụng |
|---|---|
| `F8` | Chạy xong dòng này, sang dòng kế |
| `F7` | Đi vào bên trong hàm |
| `⇧F8` | Ra khỏi hàm hiện tại |
| `⌥F8` | Tính thử một biểu thức |
| `⌥⌘R` | Chạy tiếp tới breakpoint sau |

Bấm chuột phải vào chấm đỏ để đặt điều kiện, ví dụ `alarm.id == 2L`.

**Nên đặt ở đâu?**

| Hiện tượng | Đặt breakpoint tại |
|---|---|
| Bấm nút không có gì xảy ra | Hàm `on...Click` trong ViewModel |
| Pomodoro chuyển pha sai | `advance` trong `PomodoroState.kt` |
| Hết giờ mà không tính phiên | `completeIfDue` trong `PomodoroController.kt` |
| Báo thức sai giờ | `nextTrigger` trong `Alarm.kt` |
| Tới giờ mà không reo | `onReceive` trong `AlarmReceiver.kt`, rồi `AlarmRingService.kt` |

Đồng hồ thật vẫn chạy khi app đang dừng ở breakpoint, nên phiên Pomodoro có thể hết giờ trong lúc bạn xem biến.

### Soi giao diện đang chạy

**Tools → Layout Inspector**: bấm vào một thành phần trên màn hình để biết nó là hàm nào, kích thước, lề bao nhiêu. Tương tự Widget Inspector của Flutter.

### Thử nhanh báo thức và Pomodoro

- Báo thức: chọn "Sau một lúc", nhập **1** phút, tắt màn hình và chờ.
- Pomodoro: vào Cài đặt, đặt mỗi pha **1** phút.
- Thử trường hợp app bị đóng: vuốt app khỏi danh sách gần đây. Đừng dùng **Buộc dừng**, vì Android sẽ hủy luôn báo thức đã đặt. Đó là luật của hệ điều hành, không phải lỗi app.

### Xóa dữ liệu app

Giữ icon app → **Thông tin ứng dụng** → **Bộ nhớ** → **Xóa dữ liệu**. Mọi báo thức và thống kê trong app sẽ mất.

---

## 7. Lỗi hay gặp

| Hiện tượng | Cách xử lý |
|---|---|
| Mọi file đỏ, `Cannot access class...` | Sync. Sync thành công mà vẫn đỏ thì **File → Invalidate Caches** |
| `Unresolved reference` ở `Res.string...` | `⌘F9`, rồi thêm import bằng `⌥↩` |
| `Unresolved reference` ở tên khác | Thiếu import: đặt con trỏ vào tên, bấm `⌥↩` |
| Báo AGP không được hỗ trợ | Ai đó đã nâng `agp` trong toml. Trả về bản cũ |
| `Unable to locate a Java Runtime` | Chưa chạy lệnh `export JAVA_HOME=...` ở [mục 1](#chạy-bằng-terminal) |
| Nút Run mờ đi | Sync chưa xong, hoặc chưa chọn thiết bị |
| `when` báo thiếu nhánh | Bạn vừa thêm một trường hợp mới. Đây là Kotlin nhắc bạn xử lý nó |
| Room báo sai lược đồ khi mở app | Bạn đổi bảng mà chưa tăng `version` và viết migration |
| Báo thức không reo | Kiểm tra quyền thông báo và báo thức chính xác. Máy Xiaomi: bật **Tự khởi chạy**, để pin ở **Không hạn chế** |
| `More than one device/emulator` khi dùng `adb` | Thêm mã máy: `adb -s <mã> ...`, xem mã bằng `adb devices` |

Build lỗi thì mở tab **Build** và sửa **lỗi đầu tiên** trước. Các lỗi sau thường chỉ là hệ quả.

---

## 8. Bảng tra nhanh

| Việc | Phím (macOS) |
|---|---|
| Chạy / Debug / Dừng | `⌃R` / `⌃D` / `⌘F2` |
| Build không chạy | `⌘F9` |
| Tìm mọi thứ | `⇧⇧` |
| Tìm chữ trong dự án | `⇧⌘F` |
| Tới nơi định nghĩa / nơi sử dụng | `⌘B` / `⌥F7` |
| Sửa nhanh, thêm import | `⌥↩` |
| Đổi tên ở mọi nơi | `⇧F6` |
| Căn lề code | `⌥⌘L` |
| Tìm một lệnh của Studio | `⇧⌘A` |

**Quy trình mỗi lần sửa:** tìm file ở mục 2 → sửa một thay đổi nhỏ → xem Preview hoặc Run → chạy test nếu có đụng tới `domain` → commit.
