# Giải thích màn lịch sử Pomodoro (cho người học Kotlin từ con số 0)

> Thư mục đã được chia lại (ui, domain, data). Đường dẫn trong bài này có thể là bản cũ; xem [cấu trúc hiện tại](kien-truc-android.md#2-cấu-trúc-thư-mục).

File này giải thích **vì sao** code trong [lich-su-pomodoro.md](lich-su-pomodoro.md) được viết như vậy.
Code đã được áp dụng vào dự án, tên giờ là `FocusTracking...` thay cho `FocusHistory...` và `state` thay cho `uiState`.
Đọc file kia, đọc file này khi gặp chỗ không hiểu. Có so sánh với Flutter.

Mục lục

1. [Bức tranh toàn cảnh](#1-bức-tranh-toàn-cảnh)
2. [Đọc được cú pháp Kotlin](#2-đọc-được-cú-pháp-kotlin)
3. [Vì sao chia nhiều lớp, nhiều file](#3-vì-sao-chia-nhiều-lớp-nhiều-file)
4. [Room: lưu dữ liệu](#4-room-lưu-dữ-liệu)
5. [Coroutine, Flow, StateFlow](#5-coroutine-flow-stateflow)
6. [ViewModel: sao không tự viết?](#6-viewmodel-sao-không-tự-viết)
7. [Koin: sao không tự `new`?](#7-koin-sao-không-tự-tạo-đối-tượng)
8. [Compose: vẽ màn hình](#8-compose-vẽ-màn-hình)
9. [Test và repository giả](#9-test-và-repository-giả)
10. [Lỗi hay gặp và câu hỏi tự kiểm tra](#10-lỗi-hay-gặp)

---

## 1. Bức tranh toàn cảnh

Bạn muốn: mở tab Focus, thấy các phiên đã hoàn thành.

```
Bảng focus_sessions (trên máy)
   │  FocusSessionDao          "lấy các dòng ra"
   ▼
PomodoroRepositoryImpl      "đổi dòng database thành FocusSession"
   │
   ▼
FocusHistoryViewModel          "gom theo ngày, tính Hôm nay / Hôm qua"
   │
   ▼
FocusTrackingScreen            "chỉ vẽ"
```

Dữ liệu chảy **một chiều** từ trên xuống. Khi bảng có dòng mới, mọi thứ bên dưới tự cập nhật.

## 2. Đọc được cú pháp Kotlin

| Kotlin | Nghĩa | Dart tương đương |
|---|---|---|
| `val x = 1` | biến không gán lại được | `final x = 1;` |
| `var x = 1` | biến gán lại được | `var x = 1;` |
| `val name: String` | kiểu viết **sau** tên | `final String name;` |
| `String?` | có thể là `null` | `String?` |
| `fun tong(a: Int): Int` | khai báo hàm, trả về `Int` | `int tong(int a)` |
| `"Có $n phiên"` | chèn biến vào chuỗi | `"Có $n phiên"` |

### `data class`

```kotlin
data class FocusSession(val id: Long, val finishedAt: Instant, val minutes: Int)
```

Một dòng này tạo ra: 3 thuộc tính, hàm khởi tạo, so sánh bằng nội dung (`==`), `copy()` và `toString()`.
Giống class `freezed` bên Flutter nhưng có sẵn trong ngôn ngữ. Dùng cho class chỉ để **chứa dữ liệu**.

### `interface`, dấu `:` và `override`

```kotlin
interface PomodoroRepository { fun observeSessions(): Flow<List<FocusSession>> }

class PomodoroRepositoryImpl(...) : PomodoroRepository {
    override fun observeSessions() = ...
}
```

`interface` là bản **cam kết**: "ai là repository thì phải có hàm này". Dấu `:` đọc là "thực hiện / kế thừa".
`override` là bắt buộc, để bạn không vô tình ghi đè.

Vì vậy ở bước 1 bạn thêm hàm vào interface xong thì app báo đỏ: các class đã cam kết nhưng chưa có hàm đó.

### Lambda `{ }` và `it`

```kotlin
items.sumOf { it.minutes }
```

`{ ... }` là một hàm không tên. Nếu nó chỉ có 1 tham số thì tên mặc định là `it`.
Dart: `items.fold(0, (s, e) => s + e.minutes)`.

Khi lambda là tham số **cuối**, Kotlin cho viết ra ngoài ngoặc tròn:

```kotlin
Card(Modifier.fillMaxWidth()) { ... }   // khối { } chính là tham số "content"
```

Đó là lý do code Compose không có `child:` hay `children:`.

### Tách cặp và `to`

```kotlin
.map { it to it.finishedAt.toLocalDateTime(zone) }   // tạo cặp (phiên, giờ địa phương)
.groupBy { (_, at) -> at.date }                      // _ là "phần này tôi không dùng"
```

### Hàm mở rộng (extension)

```kotlin
internal fun List<FocusSession>.groupByDay(zone: TimeZone): List<HistoryDay>
```

"Gắn thêm" hàm `groupByDay` cho danh sách phiên, không cần sửa class `List`. Gọi: `sessions.groupByDay(zone)`.
Bên trong hàm, `this` chính là danh sách đó. Dart cũng có `extension`.

### `private`, `internal`, thuộc tính tính toán

- `private`: chỉ trong file (hoặc class) này.
- `internal`: trong cả module `shared`. `groupByDay` để `internal` thay vì `private` để **test gọi được**.
- `val totalMinutes: Int get() = ...`: không lưu giá trị, mỗi lần đọc thì tính lại. Giống `int get totalMinutes`.

### `when`

```kotlin
val name = when (day.date) {
    state.today -> "Hôm nay"
    state.yesterday -> "Hôm qua"
    else -> day.date.toText()
}
```

Giống `switch` nhưng **trả về giá trị**.

## 3. Vì sao chia nhiều lớp, nhiều file?

Viết tất cả vào một màn hình vẫn chạy được. Chia ra để **mỗi chỗ chỉ có một lý do để sửa**:

| Lớp | Thư mục | Sửa khi |
|---|---|---|
| domain | `features/pomodoro/domain` | đổi quy tắc, đổi dữ liệu app cần |
| data | `features/pomodoro/data` | đổi cách lưu (Room, server...) |
| presentation | `features/focus_tracking/presentation` | đổi giao diện |

**Sao có cả `FocusSessionEntity` lẫn `FocusSession`?**
`Entity` là hình dạng của **bảng** (giờ lưu bằng số mili-giây). `FocusSession` là thứ **app** hiểu (`Instant`).
Đổi tên cột hay đổi database thì chỉ Repository phải sửa, màn hình không biết gì.

**Sao ViewModel xin `PomodoroRepository` (interface) chứ không xin `PomodoroRepositoryImpl`?**
Để test đưa vào một bản giả, không cần database thật.

Đánh đổi thật: nhiều file hơn. App làm cho vui thì không cần, dự án nhiều người làm thì đáng.

## 4. Room: lưu dữ liệu

Room là thư viện database của Google (bên dưới là SQLite), giống `drift` bên Flutter.

```kotlin
@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY finishedAtMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>
}
```

Bạn chỉ viết **khai báo** và câu SQL. Lúc build, công cụ KSP tự sinh ra code thực hiện.
Viết sai tên cột thì **lỗi ngay khi build**, không đợi tới lúc chạy.

`@Dao`, `@Query`, `@Entity` gọi là *annotation*: nhãn dán để công cụ đọc.

## 5. Coroutine, Flow, StateFlow

Đọc thêm: [bài 03](bai-hoc/03-coroutine-va-flow.md).

| Kotlin | Nghĩa | Dart |
|---|---|---|
| `suspend fun` | hàm có thể tạm dừng chờ mà không đơ màn hình, trả **1** kết quả | `Future` + `async` |
| `Flow<T>` | phát **nhiều** giá trị theo thời gian | `Stream<T>` |
| `StateFlow<T>` | Flow luôn giữ **giá trị hiện tại** | `ValueNotifier`, `BehaviorSubject` |

Vì `observeAll()` trả `Flow`, bạn không cần nút "tải lại": Pomodoro ghi một phiên mới thì Room tự phát danh sách mới.

Trong ViewModel:

```kotlin
val uiState: StateFlow<FocusHistoryUiState> = repository.observeSessions()
    .map { ... }                                   // đổi dữ liệu thô thành thứ màn hình cần
    .stateIn(
        viewModelScope,                            // chạy trong "vòng đời" nào
        SharingStarted.WhileSubscribed(5_000),     // khi nào chạy
        FocusHistoryUiState(),                     // giá trị đầu tiên
    )
```

- `viewModelScope`: ViewModel bị hủy thì mọi việc trong này **tự dừng**.
- `WhileSubscribed(5_000)`: chỉ đọc database khi có màn hình đang xem. Rời tab thì sau 5 giây ngừng.
  Đợi 5 giây để xoay máy (mất màn hình chốc lát) không làm đọc lại từ đầu.
- Giá trị đầu có `isLoading = true`. Nhờ vậy màn không chớp chữ "Chưa có phiên nào" trước khi đọc xong.

## 6. ViewModel: sao không tự viết?

Trước hết: `ViewModel` **không thuộc ngôn ngữ Kotlin**. Nó là class của thư viện AndroidX Lifecycle (Google),
bản đa nền tảng nên chạy được cả iOS. Bạn hoàn toàn có thể tự viết. Câu hỏi là tự viết thì phải lo những gì.

### Cách tự viết đơn giản nhất

```kotlin
class MyHistoryHolder { /* giữ dữ liệu */ }

@Composable
fun FocusTrackingScreen() {
    val holder = remember { MyHistoryHolder() }   // màn hình tự tạo, tự quản lý
}
```

`remember` chỉ giữ đối tượng **khi màn hình còn hiển thị**. Nên:

1. **Xoay điện thoại** → Android hủy Activity và tạo lại → holder mới, dữ liệu tải lại, lựa chọn đang có bị mất.
   Đổi ngôn ngữ, chế độ tối, chia đôi màn hình cũng vậy.
2. **Chuyển tab** → màn Focus bị gỡ khỏi cây giao diện → holder bị bỏ.
3. **Coroutine không ai tắt** → nếu holder tự tạo `CoroutineScope`, việc bên trong vẫn chạy sau khi holder bị bỏ:
   tốn pin, rò rỉ bộ nhớ.

### Muốn tự viết cho đúng

```kotlin
class MyHistoryHolder(repository: PomodoroRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    var sessions by mutableStateOf(emptyList<FocusSession>())
        private set

    init { scope.launch { repository.observeSessions().collect { sessions = it } } }

    fun close() = scope.cancel()                  // phải nhớ gọi
}

// trong Composable
val holder = remember { MyHistoryHolder(repository) }
DisposableEffect(holder) { onDispose { holder.close() } }   // phải nhớ viết
```

Đã hết rò rỉ, nhưng **vẫn mất khi xoay máy**. Muốn sống qua xoay máy thì phải cất holder ở đâu đó ngoài Activity:

- Cất vào `object` (biến toàn cục) → sống mãi, không bao giờ được dọn, test này ảnh hưởng test kia.
- Tự làm một "kho" theo từng Activity, biết phân biệt **xoay máy** với **thoát hẳn** → bạn vừa viết lại `ViewModel`.

### `ViewModel` làm sẵn những việc đó

| Việc | Tự viết | `ViewModel` |
|---|---|---|
| Sống qua xoay máy | tự làm | có sẵn |
| Dọn khi thoát hẳn | tự nhớ gọi | tự gọi |
| Coroutine tự tắt | tự tạo, tự hủy | `viewModelScope` |
| Người khác đọc code | phải học cách của bạn | ai làm Android cũng biết |

Trong app này không dùng thư viện điều hướng, nên ViewModel gắn với Activity: chuyển tab qua lại vẫn là
**cùng một** ViewModel.

### Cái `ViewModel` KHÔNG làm

Khi hệ điều hành **giết app** để lấy bộ nhớ, ViewModel cũng mất. Thứ cần giữ lâu phải lưu xuống đĩa
(Room, DataStore), hoặc dùng `rememberSaveable` cho thứ nhỏ như tab đang chọn (xem `App.kt`).

### Khi nào tự viết là đúng

Khi trạng thái chỉ thuộc về **giao diện** và mất đi cũng không sao. Dự án có sẵn ví dụ:
`LuckyWheelState` là class tự viết, tạo bằng `remember { LuckyWheelState() }` trong `Rewards.kt`,
chỉ giữ góc quay của vòng quay. Xoay máy thì vòng quay về đầu, chấp nhận được.

Quy tắc: **dữ liệu và logic của màn hình → `ViewModel`. Trạng thái hiệu ứng của một widget → class thường + `remember`.**

So với Flutter: `ViewModel` đóng vai trò giống `Cubit` hay `ChangeNotifier` được `Provider` giữ và tự `close`.

## 7. Koin: sao không tự tạo đối tượng?

`FocusHistoryViewModel` cần `repository` và `time`. Repository lại cần DataStore và DAO, DAO cần database,
database cần `Context` của Android. Tự tạo ngay trong màn hình thì màn hình phải biết hết chuỗi đó,
và có thể mở **hai** database.

Koin giống `get_it`: khai báo một lần, ai cần thì xin.

```kotlin
viewModelOf(::FocusHistoryViewModel)
```

- `::FocusHistoryViewModel` là "tham chiếu tới hàm khởi tạo". Koin đọc tham số của nó và tự tìm đủ.
- `viewModelOf` khác `singleOf`: nó tạo đúng kiểu ViewModel, để được giữ và dọn như mục 6.

```kotlin
fun FocusTrackingScreen(viewModel: FocusHistoryViewModel = koinViewModel())
```

`= koinViewModel()` là **giá trị mặc định**: gọi `FocusTrackingScreen()` thì Koin cung cấp;
muốn đưa ViewModel khác vào thì truyền tham số.

Chú ý kiểu phải là `FocusHistoryViewModel`, không phải `ViewModel` chung chung. Kiểu `ViewModel` không có `uiState`,
và thiếu `= koinViewModel()` thì dòng `FocusTrackingScreen()` trong `App.kt` sẽ lỗi.

## 8. Compose: vẽ màn hình

Đọc thêm: [bài 04](bai-hoc/04-compose.md).

- `@Composable fun` giống một Widget. Viết hoa chữ đầu theo quy ước.
- `val state by viewModel.uiState.collectAsStateWithLifecycle()`: lắng nghe StateFlow, giống `BlocBuilder`.
  State đổi thì hàm chạy lại (*recomposition*, giống `build`). App xuống nền thì ngừng lắng nghe.
- `by` giúp viết `state.days` thay vì `state.value.days`. Cần import `getValue`.

**Sao tách `FocusTrackingScreen` và `FocusHistoryContent`?**

- `Screen` nối với ViewModel (cần Koin, database).
- `Content` chỉ nhận dữ liệu rồi vẽ, nên **Preview** được ngay trong Android Studio mà không cần chạy app.

**Sao dùng `LazyColumn` chứ không `Column`?**
`LazyColumn` chỉ dựng những dòng đang thấy, như `ListView.builder`. Lịch sử có thể dài hàng nghìn dòng.

**`key = { it.id }` để làm gì?** Giúp Compose nhận ra "đây vẫn là dòng cũ" khi có dòng mới chen lên đầu.
Giống `Key` bên Flutter.

**`Modifier`** thay cho việc bọc `Padding`, `SizedBox`, `Expanded`: nối chuỗi `Modifier.fillMaxWidth().padding(16.dp)`.
`Modifier.weight(1f)` chính là `Expanded`.

**`stringResource(Res.string.history_today)`**: chữ để trong `strings.xml`, sau này thêm tiếng Anh không phải sửa code.
`%1$d` là chỗ điền số thứ nhất, `%1$s` là chỗ điền chuỗi.

## 9. Test và repository giả

```kotlin
assertEquals(listOf(25, 75), days.map { it.totalMinutes })
```

Test `groupByDay` vì đây là chỗ dễ sai nhất: `17:30Z` ngày 5 ở Việt Nam đã là `00:30` ngày 6.
Gom theo giờ UTC thì phiên nhảy sang sai ngày.

Cũng vì thế dữ liệu lưu là **một thời điểm tuyệt đối** (`Instant`), chỉ đổi sang giờ địa phương khi hiển thị.
Và giờ hiện tại lấy qua `TimeProvider` thay vì gọi thẳng đồng hồ: test có thể "đặt giờ" tùy ý.

`FakePomodoroRepository` là bản giả chạy trong bộ nhớ. Nó cũng `: PomodoroRepository` nên khi interface
thêm hàm, nó phải thêm theo (bước 4). `flowOf(emptyList())` = phát một danh sách rỗng rồi xong.

## 10. Lỗi hay gặp

| Hiện tượng | Nguyên nhân |
|---|---|
| `Class ... does not implement abstract member` | chưa thêm `override fun observeSessions()` |
| `Unresolved reference 'history_today'` | chưa thêm vào `strings.xml` hoặc chưa build (`⌘F9`) |
| `No value passed for parameter 'viewModel'` | thiếu `= koinViewModel()` |
| App văng khi mở tab Focus, log có `NoDefinitionFoundException` | quên `viewModelOf(::FocusHistoryViewModel)` |
| `Property delegate must have a 'getValue' method` | thiếu `import androidx.compose.runtime.getValue` |

### Tự kiểm tra (trả lời được là đã hiểu)

1. Xoay máy thì cái gì bị tạo lại, cái gì còn?
2. Đổi Room sang gọi API thì phải sửa những file nào?
3. Vì sao thêm một phiên mới mà không cần gọi hàm tải lại?
4. Khi nào dùng `ViewModel`, khi nào chỉ cần `remember`?

<details><summary>Đáp án</summary>

1. Activity và giao diện được tạo lại; ViewModel còn.
2. Chỉ lớp data (Repository, DAO) và phần khai báo Koin.
3. `observeAll()` trả `Flow`, Room tự phát lại khi bảng đổi.
4. Dữ liệu và logic màn hình dùng `ViewModel`; trạng thái hiệu ứng mất được thì dùng `remember`.

</details>

<!-- code-day-du -->
## Ôn lại theo 5W1H

Code đầy đủ của màn này: [lịch sử Pomodoro](lich-su-pomodoro.md#code-đầy-đủ-và-giải-thích).

| File / khối | What | When | Where | Why | How |
|---|---|---|---|---|---|
| `FocusSession` | một phiên đã xong | đọc lịch sử | domain | domain không lộ bảng | `data class` |
| `FocusSessionDao` | truy vấn bảng | bảng đổi | data | SQL kiểm tra lúc build | `@Query` trả `Flow` |
| `PomodoroRepository` | cổng dữ liệu | ViewModel đọc | domain + data | ẩn Room | `map` entity sang model |
| `FocusTrackingViewModel` | tạo state | mở tab Focus | ui | UI chỉ vẽ | `map` + `stateIn` |
| `FocusTrackingScreen` | vẽ danh sách | state đổi | ui | đủ trạng thái trống và có dữ liệu | `LazyColumn` |
| `groupByDay` | gom theo ngày | mỗi lần dữ liệu phát | ui | ngày phụ thuộc múi giờ | `toLocalDateTime` rồi `groupBy` |
