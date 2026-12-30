# Đa ngôn ngữ trên Android: Anh + Việt, có nút chọn trong app

Bài này đi từ kiến thức đến code. Làm theo thứ tự, mỗi phần giải thích **vì sao** trước khi đưa **code**.

## 0. Bức tranh chung

| Flutter | Ở đây |
|---|---|
| `intl`, file `.arb` | file `strings.xml` |
| `l10n/app_vi.arb` | thư mục `values-vi/` |
| `AppLocalizations.of(context).save` | `stringResource(Res.string.save)` |
| `ICU plural` | `<plurals>` + `pluralStringResource` |
| `MaterialApp(locale: ...)` | `ProvideAppLocale(language) { ... }` |
| `shared_preferences` | `SharedPreferences` / `LocaleManager` |

Vài từ cần biết:
- **i18n** (internationalization): viết code sao cho *dịch được*. **l10n** (localization): *dịch* sang một ngôn ngữ cụ thể.
- **Locale**: ngôn ngữ kèm vùng, ví dụ `en-US`, `vi`. Mã viết theo chuẩn BCP 47.
- **Resource qualifier**: hậu tố của thư mục. Android tự chọn `values-vi/` khi máy dùng tiếng Việt, không có thì rơi về `values/`.

Dự án có **hai nơi chứa chuỗi**, vì hai nơi đọc khác nhau:

| Nơi | Ai đọc | Đọc bằng |
|---|---|---|
| `shared/src/commonMain/composeResources/` | giao diện Compose | `stringResource(Res.string.x)` |
| `androidApp/src/main/res/` | service, thông báo (không có Compose) | `context.getString(R.string.x)` |

## 1. Chuỗi

**Kiến thức**
- Tiếng Anh đặt ở `values/` (mặc định): máy tiếng Nhật, Pháp... sẽ thấy tiếng Anh.
- Hai file phải có **cùng khóa, cùng tham số**. `%1$d` là số thứ nhất, `%2$s` là chữ thứ hai. Đánh số để bản dịch đảo được thứ tự.
- Không ghép câu từ mảnh chữ cứng trong code, vì mỗi ngôn ngữ có trật tự từ khác nhau.
- **Số nhiều:** tiếng Anh có "1 minute" và "2 minutes", tiếng Việt chỉ có một dạng. `<plurals>` để hệ thống tự chọn. `quantity` là *loại* số theo ngữ pháp, không phải con số.
- `pluralStringResource(res, count, count)`: `count` đầu để chọn dạng, `count` sau để điền vào `%1$d`.
- Câu có hai số lượng (giờ và phút) thì làm hai plurals rồi ghép qua một chuỗi mẫu.

Tạo/thay các file sau.

`shared/src/commonMain/composeResources/values/strings.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Tiếng Anh, cũng là bản mặc định khi máy dùng ngôn ngữ chưa được dịch. -->
<resources>
    <string name="tab_pomodoro">Pomodoro</string>
    <string name="tab_alarm">Alarm</string>
    <string name="tab_focus_tracking">Focus</string>
    <string name="tab_rewards">Rewards</string>
    <string name="cancel">Cancel</string>
    <string name="save">Save</string>
    <string name="phase_focus">Focus</string>
    <string name="phase_short_break">Short break</string>
    <string name="phase_long_break">Long break</string>
    <string name="start">Start</string>
    <string name="pause">Pause</string>
    <string name="resume">Resume</string>
    <string name="reset">Reset</string>
    <string name="skip">Skip</string>
    <string name="settings">Settings</string>
    <string name="focus_minutes">Focus (minutes)</string>
    <string name="short_break_minutes">Short break (minutes)</string>
    <string name="long_break_minutes">Long break (minutes)</string>
    <string name="sessions_before_long">Sessions before long break</string>
    <string name="auto_start">Auto-start next session</string>
    <string name="allowed_range">From %1$d to %2$d</string>
    <string name="alarm_empty">No alarms yet. Tap + to add one.</string>
    <string name="alarm_unsupported">Alarms currently work on Android only.</string>
    <string name="alarm_add">Add alarm</string>
    <string name="alarm_edit">Edit alarm</string>
    <string name="alarm_delete">Delete alarm</string>
    <string name="alarm_enabled">Alarm enabled</string>
    <string name="mode_after">After a while</string>
    <string name="mode_at">At a time</string>
    <string name="after_minutes">Wake me in (minutes)</string>
    <string name="label">Note (optional)</string>
    <string name="rings_soon">Rings in less than 1 minute</string>
    <string name="alarm_off">Off</string>
    <string name="every_day">Every day</string>
    <string name="mon">Mon</string>
    <string name="tue">Tue</string>
    <string name="wed">Wed</string>
    <string name="thu">Thu</string>
    <string name="fri">Fri</string>
    <string name="sat">Sat</string>
    <string name="sun">Sun</string>
    <string name="ringing_title">Wake up!</string>
    <string name="dismiss">Dismiss</string>
    <string name="snooze">Snooze %1$d min</string>
    <string name="wheel_title">Lucky wheel</string>
    <string name="wheel_subtitle">Spin to treat yourself</string>
    <string name="wheel_hub">SPIN</string>
    <string name="wheel_spin">Spin now</string>
    <string name="wheel_spinning">Spinning…</string>
    <string name="wheel_won">Congratulations! You won</string>
    <string name="wheel_again">Spin again</string>
    <string name="wheel_close">Close</string>
    <string name="history_empty">No sessions yet. Finish a Pomodoro session to see it here.</string>
    <string name="history_total">Total</string>
    <string name="history_today">Today</string>
    <string name="history_yesterday">Yesterday</string>
    <string name="history_finished_at">Finished at %1$s</string>
    <string name="tab_profile">Profile</string>
    <string name="language_title">Language</string>
    <string name="language_system">System default</string>
    <string name="session_progress">Sessions done: %1$d/%2$d</string>
    <string name="today_stats">Today: %1$s, %2$s</string>
    <string name="history_summary">%1$s · %2$s</string>
    <string name="rings_in">Rings in %1$s</string>
    <string name="prize_milk_tea">Bubble tea</string>
    <string name="prize_movie">Watch a movie</string>
    <string name="prize_sleep_in">Sleep in</string>
    <string name="prize_game">Play a game</string>
    <string name="prize_walk">Take a walk</string>
    <string name="prize_snack">Have a snack</string>
    <string name="prize_comic">Read comics</string>
    <string name="prize_surprise">Surprise gift</string>

    <plurals name="sessions_count">
        <item quantity="one">%1$d session</item>
        <item quantity="other">%1$d sessions</item>
    </plurals>
    <plurals name="minutes_count">
        <item quantity="one">%1$d minute</item>
        <item quantity="other">%1$d minutes</item>
    </plurals>
    <plurals name="hours_count">
        <item quantity="one">%1$d hour</item>
        <item quantity="other">%1$d hours</item>
    </plurals>
    <plurals name="after_summary">
        <item quantity="one">In %1$d minute</item>
        <item quantity="other">In %1$d minutes</item>
    </plurals>
</resources>
```

`shared/src/commonMain/composeResources/values-vi/strings.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Tiếng Việt. Khóa phải giống hệt values/strings.xml. -->
<resources>
    <string name="tab_pomodoro">Pomodoro</string>
    <string name="tab_alarm">Báo thức</string>
    <string name="tab_focus_tracking">Focus</string>
    <string name="tab_rewards">Rewards</string>
    <string name="cancel">Hủy</string>
    <string name="save">Lưu</string>
    <string name="phase_focus">Tập trung</string>
    <string name="phase_short_break">Nghỉ ngắn</string>
    <string name="phase_long_break">Nghỉ dài</string>
    <string name="start">Bắt đầu</string>
    <string name="pause">Tạm dừng</string>
    <string name="resume">Tiếp tục</string>
    <string name="reset">Đặt lại</string>
    <string name="skip">Bỏ qua</string>
    <string name="settings">Cài đặt</string>
    <string name="focus_minutes">Tập trung (phút)</string>
    <string name="short_break_minutes">Nghỉ ngắn (phút)</string>
    <string name="long_break_minutes">Nghỉ dài (phút)</string>
    <string name="sessions_before_long">Số phiên trước khi nghỉ dài</string>
    <string name="auto_start">Tự chạy phiên kế tiếp</string>
    <string name="allowed_range">Từ %1$d đến %2$d</string>
    <string name="alarm_empty">Chưa có báo thức. Bấm + để thêm.</string>
    <string name="alarm_unsupported">Báo thức hiện chỉ chạy trên Android.</string>
    <string name="alarm_add">Thêm báo thức</string>
    <string name="alarm_edit">Sửa báo thức</string>
    <string name="alarm_delete">Xóa báo thức</string>
    <string name="alarm_enabled">Bật báo thức</string>
    <string name="mode_after">Sau một lúc</string>
    <string name="mode_at">Lúc mấy giờ</string>
    <string name="after_minutes">Dậy sau (phút)</string>
    <string name="label">Ghi chú (không bắt buộc)</string>
    <string name="rings_soon">Reo trong chưa đầy 1 phút</string>
    <string name="alarm_off">Đang tắt</string>
    <string name="every_day">Hằng ngày</string>
    <string name="mon">T2</string>
    <string name="tue">T3</string>
    <string name="wed">T4</string>
    <string name="thu">T5</string>
    <string name="fri">T6</string>
    <string name="sat">T7</string>
    <string name="sun">CN</string>
    <string name="ringing_title">Dậy thôi!</string>
    <string name="dismiss">Tắt</string>
    <string name="snooze">Báo lại sau %1$d phút</string>
    <string name="wheel_title">Vòng quay may mắn</string>
    <string name="wheel_subtitle">Quay để tự thưởng cho mình một món nhé</string>
    <string name="wheel_hub">QUAY</string>
    <string name="wheel_spin">Quay ngay</string>
    <string name="wheel_spinning">Đang quay…</string>
    <string name="wheel_won">Chúc mừng! Bạn trúng</string>
    <string name="wheel_again">Quay tiếp</string>
    <string name="wheel_close">Đóng</string>
    <string name="history_empty">Chưa có phiên nào. Hoàn thành một phiên Pomodoro để thấy ở đây.</string>
    <string name="history_total">Tổng cộng</string>
    <string name="history_today">Hôm nay</string>
    <string name="history_yesterday">Hôm qua</string>
    <string name="history_finished_at">Xong lúc %1$s</string>
    <string name="tab_profile">Cá nhân</string>
    <string name="language_title">Ngôn ngữ</string>
    <string name="language_system">Theo hệ thống</string>
    <string name="session_progress">Đã xong %1$d/%2$d phiên</string>
    <string name="today_stats">Hôm nay: %1$s, %2$s</string>
    <string name="history_summary">%1$s · %2$s</string>
    <string name="rings_in">Reo sau %1$s</string>
    <string name="prize_milk_tea">Trà sữa</string>
    <string name="prize_movie">Xem phim</string>
    <string name="prize_sleep_in">Ngủ nướng</string>
    <string name="prize_game">Chơi game</string>
    <string name="prize_walk">Đi dạo</string>
    <string name="prize_snack">Ăn vặt</string>
    <string name="prize_comic">Đọc truyện</string>
    <string name="prize_surprise">Quà bất ngờ</string>

    <plurals name="sessions_count">
        <item quantity="other">%1$d phiên</item>
    </plurals>
    <plurals name="minutes_count">
        <item quantity="other">%1$d phút</item>
    </plurals>
    <plurals name="hours_count">
        <item quantity="other">%1$d giờ</item>
    </plurals>
    <plurals name="after_summary">
        <item quantity="other">Sau %1$d phút</item>
    </plurals>
</resources>
```

`androidApp/src/main/res/values/strings.xml` (`translatable="false"`: tên app không cần dịch)
```xml
<resources>
    <string name="app_name" translatable="false">Kalarm</string>
    <!-- Chữ dùng trong thông báo hệ thống, nơi không có Compose. -->
    <string name="channel_alarm">Ringing alarm</string>
    <string name="channel_timer">Pomodoro running</string>
    <string name="channel_finished">Pomodoro finished</string>
    <string name="alarm_ringing">Wake up!</string>
    <string name="dismiss">Dismiss</string>
    <string name="snooze">Snooze</string>
    <string name="phase_focus">Focus</string>
    <string name="phase_short_break">Short break</string>
    <string name="phase_long_break">Long break</string>
    <string name="finished_title">Time\'s up: %1$s</string>
    <string name="finished_next">Next: %1$s</string>
</resources>
```

`androidApp/src/main/res/values-vi/strings.xml`
```xml
<resources>
    <!-- Chữ dùng trong thông báo hệ thống, nơi không có Compose. -->
    <string name="channel_alarm">Báo thức đang reo</string>
    <string name="channel_timer">Pomodoro đang chạy</string>
    <string name="channel_finished">Hết phiên Pomodoro</string>
    <string name="alarm_ringing">Dậy thôi!</string>
    <string name="dismiss">Tắt</string>
    <string name="snooze">Báo lại</string>
    <string name="phase_focus">Tập trung</string>
    <string name="phase_short_break">Nghỉ ngắn</string>
    <string name="phase_long_break">Nghỉ dài</string>
    <string name="finished_title">Hết giờ: %1$s</string>
    <string name="finished_next">Tiếp theo: %1$s</string>
</resources>
```


> Sau bước này, Sync Gradle rồi build một lần để Studio sinh ra `Res.string.*` mới.

## 2. Sửa màn hình dùng chuỗi mới

Cách đọc các khối dưới: dòng `-` là xóa, dòng `+` là thêm, còn lại giữ nguyên.

**Kiến thức:** `stringResource` là hàm `@Composable`, chỉ gọi được trong hàm `@Composable`. Vì vậy `SamplePrizes` (một biến) phải đổi thành hàm `samplePrizes()`: biến chỉ tính một lần, đổi ngôn ngữ sẽ không đổi theo.

`shared/src/commonMain/kotlin/com/king/kalarm/features/pomodoro/ui/PomodoroScreen.kt`
```diff
@@
 import com.king.kalarm.features.pomodoro.ui.component.PomodoroSettingsDialog
 import kalarm.shared.generated.resources.Res
 import kalarm.shared.generated.resources.ic_tune
+import kalarm.shared.generated.resources.minutes_count
 import kalarm.shared.generated.resources.pause
 import kalarm.shared.generated.resources.phase_focus
 import kalarm.shared.generated.resources.phase_long_break
@@
 import kalarm.shared.generated.resources.reset
 import kalarm.shared.generated.resources.resume
 import kalarm.shared.generated.resources.session_progress
+import kalarm.shared.generated.resources.sessions_count
 import kalarm.shared.generated.resources.settings
 import kalarm.shared.generated.resources.skip
 import kalarm.shared.generated.resources.start
 import kalarm.shared.generated.resources.today_stats
 import kotlin.time.Duration.Companion.minutes
 import org.jetbrains.compose.resources.painterResource
+import org.jetbrains.compose.resources.pluralStringResource
 import org.jetbrains.compose.resources.stringResource
 import org.koin.compose.viewmodel.koinViewModel
 
@@
             }
             OutlinedButton(onClick = { onEvent(PomodoroEvent.SkipClicked) }) { Text(stringResource(Res.string.skip)) }
         }
-        Text(stringResource(Res.string.today_stats, state.today.sessions, state.today.minutes))
+        Text(stringResource(
+                Res.string.today_stats,
+                pluralStringResource(Res.plurals.sessions_count, state.today.sessions, state.today.sessions),
+                pluralStringResource(Res.plurals.minutes_count, state.today.minutes, state.today.minutes),
+            ),)
     }
 }
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/rewards/ui/RewardsScreen.kt`
```diff
@@
 import com.king.kalarm.features.rewards.ui.component.LuckyWheelState
 import com.king.kalarm.features.rewards.ui.component.WheelPrize
 import kalarm.shared.generated.resources.Res
+import kalarm.shared.generated.resources.prize_comic
+import kalarm.shared.generated.resources.prize_game
+import kalarm.shared.generated.resources.prize_milk_tea
+import kalarm.shared.generated.resources.prize_movie
+import kalarm.shared.generated.resources.prize_sleep_in
+import kalarm.shared.generated.resources.prize_snack
+import kalarm.shared.generated.resources.prize_surprise
+import kalarm.shared.generated.resources.prize_walk
 import kalarm.shared.generated.resources.wheel_again
 import kalarm.shared.generated.resources.wheel_close
 import kalarm.shared.generated.resources.wheel_hub
@@
 import kotlinx.coroutines.launch
 import org.jetbrains.compose.resources.stringResource
 
-/** Danh sách mẫu. Sửa ở đây để đổi phần thưởng. */
-private val SamplePrizes = listOf(
-    WheelPrize("Trà sữa", "🧋", Color(0xFFE91E63)),
-    WheelPrize("Xem phim", "🎬", Color(0xFF7E57C2)),
-    WheelPrize("Ngủ nướng", "😴", Color(0xFF3F51B5)),
-    WheelPrize("Chơi game", "🎮", Color(0xFF0097A7)),
-    WheelPrize("Đi dạo", "🚶", Color(0xFF2E7D32)),
-    WheelPrize("Ăn vặt", "🍿", Color(0xFFEF6C00)),
-    WheelPrize("Đọc truyện", "📚", Color(0xFF8D6E63)),
-    WheelPrize("Quà bất ngờ", "🎁", Color(0xFFD32F2F)),
+/** Danh sách mẫu. Sửa ở đây để đổi phần thưởng. Là @Composable vì tên lấy theo ngôn ngữ. */
+@Composable
+private fun samplePrizes(): List<WheelPrize> = listOf(
+    WheelPrize(stringResource(Res.string.prize_milk_tea), "🧋", Color(0xFFE91E63)),
+    WheelPrize(stringResource(Res.string.prize_movie), "🎬", Color(0xFF7E57C2)),
+    WheelPrize(stringResource(Res.string.prize_sleep_in), "😴", Color(0xFF3F51B5)),
+    WheelPrize(stringResource(Res.string.prize_game), "🎮", Color(0xFF0097A7)),
+    WheelPrize(stringResource(Res.string.prize_walk), "🚶", Color(0xFF2E7D32)),
+    WheelPrize(stringResource(Res.string.prize_snack), "🍿", Color(0xFFEF6C00)),
+    WheelPrize(stringResource(Res.string.prize_comic), "📚", Color(0xFF8D6E63)),
+    WheelPrize(stringResource(Res.string.prize_surprise), "🎁", Color(0xFFD32F2F)),
 )
 
 /**
@@
  */
 @Composable
 fun RewardsScreen(
-    prizes: List<WheelPrize> = SamplePrizes,
+    prizes: List<WheelPrize> = samplePrizes(),
     onResult: (WheelPrize) -> Unit = {},
 ) {
     val wheel = remember { LuckyWheelState() }
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/alarm/ui/AlarmScreen.kt`
```diff
@@
 import androidx.compose.ui.tooling.preview.Preview
 import androidx.compose.ui.unit.dp
 import androidx.lifecycle.compose.collectAsStateWithLifecycle
+import com.king.kalarm.core.i18n.format
 import com.king.kalarm.core.ui.KalarmTheme
 import com.king.kalarm.features.alarm.domain.model.Alarm
 import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
@@
 import kalarm.shared.generated.resources.alarm_unsupported
 import kalarm.shared.generated.resources.every_day
 import kalarm.shared.generated.resources.fri
+import kalarm.shared.generated.resources.hours_count
 import kalarm.shared.generated.resources.ic_add
 import kalarm.shared.generated.resources.ic_delete
+import kalarm.shared.generated.resources.minutes_count
 import kalarm.shared.generated.resources.mon
-import kalarm.shared.generated.resources.rings_in_hours
-import kalarm.shared.generated.resources.rings_in_minutes
+import kalarm.shared.generated.resources.rings_in
 import kalarm.shared.generated.resources.rings_soon
 import kalarm.shared.generated.resources.sat
 import kalarm.shared.generated.resources.settings
@@
 import kotlinx.datetime.DayOfWeek
 import kotlinx.datetime.LocalTime
 import org.jetbrains.compose.resources.painterResource
+import org.jetbrains.compose.resources.pluralStringResource
 import org.jetbrains.compose.resources.stringResource
 import org.koin.compose.viewmodel.koinViewModel
 
@@
 
 @Composable
 private fun AlarmSchedule.title(): String = when (this) {
-    is AlarmSchedule.After -> stringResource(Res.string.after_summary, duration.inWholeMinutes.toInt())
-    is AlarmSchedule.At -> time.toText()
+    is AlarmSchedule.After -> duration.inWholeMinutes.toInt().let { pluralStringResource(Res.plurals.after_summary, it, it) }
+    is AlarmSchedule.At -> time.format()
 }
 
-private fun LocalTime.toText(): String =
-    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
-
 @Composable
 private fun Duration?.ringsInText(): String {
     if (this == null) return stringResource(Res.string.alarm_off)
     val hours = inWholeHours.toInt()
     val minutes = (inWholeMinutes % 60).toInt()
     return when {
-        hours > 0 -> stringResource(Res.string.rings_in_hours, hours, minutes)
-        minutes > 0 -> stringResource(Res.string.rings_in_minutes, minutes)
+        hours > 0 -> stringResource(
+            Res.string.rings_in,
+            pluralStringResource(Res.plurals.hours_count, hours, hours) + " " +
+                pluralStringResource(Res.plurals.minutes_count, minutes, minutes),
+        )
+        minutes > 0 -> stringResource(Res.string.rings_in, pluralStringResource(Res.plurals.minutes_count, minutes, minutes))
         else -> stringResource(Res.string.rings_soon)
     }
 }
```

`shared/src/commonMain/kotlin/com/king/kalarm/features/focus_tracking/ui/FocusTrackingScreen.kt`
```diff
@@
 import androidx.compose.ui.tooling.preview.Preview
 import androidx.compose.ui.unit.dp
 import androidx.lifecycle.compose.collectAsStateWithLifecycle
+import com.king.kalarm.core.i18n.format
 import com.king.kalarm.core.ui.KalarmTheme
 import kalarm.shared.generated.resources.Res
 import kalarm.shared.generated.resources.history_empty
@@
 import kalarm.shared.generated.resources.history_today
 import kalarm.shared.generated.resources.history_total
 import kalarm.shared.generated.resources.history_yesterday
+import kalarm.shared.generated.resources.minutes_count
+import kalarm.shared.generated.resources.sessions_count
 import kotlinx.datetime.LocalDate
 import kotlinx.datetime.LocalTime
+import org.jetbrains.compose.resources.pluralStringResource
 import org.jetbrains.compose.resources.stringResource
 import org.koin.compose.viewmodel.koinViewModel
 
@@
         Column(Modifier.padding(20.dp)) {
             Text(stringResource(Res.string.history_total), style = MaterialTheme.typography.titleMedium)
             Text(
-                stringResource(Res.string.history_summary, sessions, minutes),
+                historySummary(sessions, minutes),
                 style = MaterialTheme.typography.headlineMedium,
                 color = MaterialTheme.colorScheme.primary,
             )
@@
     val name = when (day.date) {
         state.today -> stringResource(Res.string.history_today)
         state.yesterday -> stringResource(Res.string.history_yesterday)
-        else -> day.date.toText()
+        else -> day.date.format()
     }
     Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
         Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
         Text(
-            stringResource(Res.string.history_summary, day.items.size, day.totalMinutes),
+            historySummary(day.items.size, day.totalMinutes),
             style = MaterialTheme.typography.bodySmall,
             color = MaterialTheme.colorScheme.onSurfaceVariant,
         )
@@
 private fun SessionRow(item: HistoryItem) {
     Card(Modifier.fillMaxWidth()) {
         Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
-            Text(stringResource(Res.string.history_finished_at, item.time.toText()), Modifier.weight(1f))
+            Text(stringResource(Res.string.history_finished_at, item.time.format()), Modifier.weight(1f))
             Text("${item.minutes}\u2032", style = MaterialTheme.typography.titleMedium)
         }
     }
 }
 
-private fun LocalTime.toText(): String =
-    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
-
-private fun LocalDate.toText(): String =
-    "${day.toString().padStart(2, '0')}/${(month.ordinal + 1).toString().padStart(2, '0')}/$year"
+@Composable
+private fun historySummary(sessions: Int, minutes: Int): String = stringResource(
+    Res.string.history_summary,
+    pluralStringResource(Res.plurals.sessions_count, sessions, sessions),
+    pluralStringResource(Res.plurals.minutes_count, minutes, minutes),
+)
 
 @Preview(showBackground = true)
 @Composable
```


Hàm `format()` trong hai file cuối được viết ở bước 3.

## 3. Lõi ngôn ngữ

**Kiến thức**
- `expect` / `actual`: `commonMain` khai báo "cần một hàm thế này", mỗi nền tảng viết phần thật. Gần giống conditional import trong Dart.
- `interface` + Koin: cùng ý đó nhưng cho đối tượng, giống `AlarmScheduler` sẵn có. Dùng khi phần cài đặt cần `Context`.
- `CompositionLocal`: giá trị truyền ngầm xuống cả cây giao diện, giống `InheritedWidget`. `LocalContext` và `LocalConfiguration` là hai giá trị như vậy. Thay chúng thì mọi `stringResource` bên dưới đọc theo ngôn ngữ mới.
- Định dạng ngày giờ: đừng ghép tay `dd/MM/yyyy`. Người Mỹ viết tháng trước, và nhiều người dùng giờ 12h.

Tạo mới trong `shared/src/commonMain/kotlin/com/king/kalarm/core/i18n/`:

`AppLanguage.kt`
```kotlin
package com.king.kalarm.core.i18n

/** [tag] là mã BCP 47. null nghĩa là theo ngôn ngữ của máy. */
enum class AppLanguage(val tag: String?) {
    System(null),
    English("en"),
    Vietnamese("vi"),
}

/** Nơi lưu lựa chọn ngôn ngữ. Mỗi nền tảng tự cài đặt rồi đăng ký với Koin. */
interface LanguageStore {
    fun get(): AppLanguage
    fun set(language: AppLanguage)
}
```

`ProvideAppLocale.kt`
```kotlin
package com.king.kalarm.core.i18n

import androidx.compose.runtime.Composable

/** Mọi chuỗi bên trong [content] được đọc theo [language]. */
@Composable
expect fun ProvideAppLocale(language: AppLanguage, content: @Composable () -> Unit)
```

`DateTimeFormat.kt`
```kotlin
package com.king.kalarm.core.i18n

import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/** Giờ theo kiểu 12h/24h của máy. */
@Composable
expect fun LocalTime.format(): String

/** Ngày ngắn theo ngôn ngữ đang dùng. */
@Composable
expect fun LocalDate.format(): String
```

Tạo mới trong `shared/src/androidMain/kotlin/com/king/kalarm/core/i18n/`:

`ProvideAppLocale.android.kt` (dựa theo [hướng dẫn của JetBrains](https://kotlinlang.org/docs/multiplatform/compose-resource-environment.html), là cách tạm vì Compose chưa có API chung)
```kotlin
package com.king.kalarm.core.i18n

import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

@Composable
actual fun ProvideAppLocale(language: AppLanguage, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = language.tag?.let(Locale::forLanguageTag) ?: configuration.locales[0]
    // Cho code đọc Locale.getDefault().
    Locale.setDefault(locale)

    val localizedConfiguration = remember(configuration, locale) {
        Configuration(configuration).apply { setLocale(locale) }
    }
    val localizedContext = remember(context, localizedConfiguration) {
        // Bọc context cũ (không thay hẳn) để vẫn lần ra được Activity.
        object : ContextWrapper(context) {
            private val localized = context.createConfigurationContext(localizedConfiguration).resources
            override fun getResources(): Resources = localized
        }
    }
    CompositionLocalProvider(
        LocalConfiguration provides localizedConfiguration,
        LocalContext provides localizedContext,
        content = content,
    )
}
```

`DateTimeFormat.android.kt`
```kotlin
package com.king.kalarm.core.i18n

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Calendar
import java.util.GregorianCalendar
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

@Composable
actual fun LocalTime.format(): String {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return DateFormat.getTimeFormat(LocalContext.current).format(calendar.time)
}

@Composable
actual fun LocalDate.format(): String {
    val locale = LocalConfiguration.current.locales[0]
    val date = GregorianCalendar(year, month.ordinal, day).time
    return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, locale).format(date)
}
```


## 4. Lưu lựa chọn và thông báo

**Kiến thức**
- **Android 13+** có sẵn ngôn ngữ riêng cho từng app (`LocaleManager`). Hệ thống lưu giúp, đồng bộ với Cài đặt máy, và tự vẽ lại Activity khi đổi.
- **Android 12 trở xuống** không có, app tự lưu bằng `SharedPreferences`. Dùng nó thay vì DataStore vì đọc được ngay, không cần coroutine.
- Service và thông báo không đi qua Compose, nên `ProvideAppLocale` không tác dụng. Chúng cần một `Context` đã đổi ngôn ngữ: `localized()`.
- **Kênh thông báo** chỉ đặt tên lúc tạo. Muốn đổi tên thì gọi tạo lại cùng `id`.

Tạo `androidApp/src/main/kotlin/com/king/kalarm/AndroidLanguageStore.kt`:
```kotlin
package com.king.kalarm

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.king.kalarm.core.i18n.AppLanguage
import com.king.kalarm.core.i18n.LanguageStore
import java.util.Locale

private const val FILE = "language"
private const val KEY = "tag"

/**
 * Android 13+: hệ thống giữ lựa chọn (đồng bộ với Cài đặt máy).
 * Cũ hơn: tự lưu bằng SharedPreferences, đọc đồng bộ được nên service dùng ngay.
 */
class AndroidLanguageStore(private val context: Context) : LanguageStore {
    override fun get(): AppLanguage {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (locales.isEmpty) null else locales[0].language
        } else {
            context.savedLanguageTag()
        }
        return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.System
    }

    override fun set(language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                language.tag?.let { LocaleList.forLanguageTags(it) } ?: LocaleList.getEmptyLocaleList()
        } else {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, language.tag).apply()
            createNotificationChannels(context)
        }
    }
}

private fun Context.savedLanguageTag(): String? =
    getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)

/** Context để lấy chuỗi ở nơi không có Compose (service, thông báo). */
fun Context.localized(): Context {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return this // hệ thống đã lo
    val tag = savedLanguageTag() ?: return this
    val configuration = Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
    return createConfigurationContext(configuration)
}
```

Sửa:

`androidApp/src/main/kotlin/com/king/kalarm/Notifications.kt`
```diff
@@
 
 /** Từ Android 8, mỗi thông báo phải thuộc một kênh để người dùng bật/tắt riêng từng loại. */
 fun createNotificationChannels(context: Context) {
+    val texts = context.localized()
     fun channel(id: String, name: Int, importance: Int, silent: Boolean) =
         NotificationChannelCompat.Builder(id, importance)
-            .setName(context.getString(name))
+            .setName(texts.getString(name))
             .apply { if (silent) setSound(null, null) }
             .build()
```

`androidApp/src/main/kotlin/com/king/kalarm/KalarmApplication.kt`
```diff
@@
 package com.king.kalarm
 
 import android.app.Application
+import android.content.res.Configuration
 import com.king.kalarm.alarm.AndroidAlarmScheduler
 import com.king.kalarm.alarm.RingingState
 import com.king.kalarm.core.data.createDatabase
 import com.king.kalarm.core.data.createPreferences
+import com.king.kalarm.core.i18n.LanguageStore
 import com.king.kalarm.di.initKoin
 import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
 import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
@@
     singleOf(::AndroidAlarmScheduler) bind AlarmScheduler::class
     singleOf(::AndroidPomodoroReminder) bind PomodoroReminder::class
     singleOf(::RingingState)
+    single<LanguageStore> { AndroidLanguageStore(androidContext()) }
     // Coroutine sống cùng app. SupervisorJob: một việc lỗi không kéo các việc khác hủy theo.
     single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
 }
@@
         createNotificationChannels(this)
         initKoin(androidModule) { androidContext(this@KalarmApplication) }
     }
+
+    // Đổi ngôn ngữ thì đặt lại tên các kênh thông báo.
+    override fun onConfigurationChanged(newConfig: Configuration) {
+        super.onConfigurationChanged(newConfig)
+        createNotificationChannels(this)
+    }
 }
```

`androidApp/src/main/kotlin/com/king/kalarm/alarm/AlarmRingService.kt`
```diff
@@
 import com.king.kalarm.R
 import com.king.kalarm.features.alarm.domain.usecase.HandleAlarmFired
 import com.king.kalarm.features.alarm.domain.usecase.SnoozeAlarm
+import com.king.kalarm.localized
 import kotlin.time.Duration.Companion.minutes
 import kotlinx.coroutines.CoroutineScope
 import kotlinx.coroutines.MainScope
@@
         val fullScreen = PendingIntent.getActivity(
             this, 0, Intent(this, RingingActivity::class.java), PENDING_INTENT_FLAGS,
         )
+        val texts = localized()
         val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ALARM)
             .setSmallIcon(R.drawable.ic_alarm)
-            .setContentTitle(getString(R.string.alarm_ringing))
+            .setContentTitle(texts.getString(R.string.alarm_ringing))
             .setContentText(label)
             .setCategory(NotificationCompat.CATEGORY_ALARM)
             .setPriority(NotificationCompat.PRIORITY_HIGH)
@@
             .setContentIntent(fullScreen)
             // Máy đang khóa: mở toàn màn hình. Đang dùng máy: chỉ hiện thông báo nổi.
             .setFullScreenIntent(fullScreen, true)
-            .addAction(0, getString(R.string.dismiss), actionIntent(ACTION_DISMISS))
-            .addAction(0, getString(R.string.snooze), actionIntent(ACTION_SNOOZE))
+            .addAction(0, texts.getString(R.string.dismiss), actionIntent(ACTION_DISMISS))
+            .addAction(0, texts.getString(R.string.snooze), actionIntent(ACTION_SNOOZE))
             .build()
 
         val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
```

`androidApp/src/main/kotlin/com/king/kalarm/pomodoro/AndroidPomodoroReminder.kt`
```diff
@@
 import com.king.kalarm.features.pomodoro.domain.model.PomodoroState
 import com.king.kalarm.features.pomodoro.domain.model.TimerStatus
 import com.king.kalarm.features.pomodoro.domain.system.PomodoroReminder
+import com.king.kalarm.localized
 import com.king.kalarm.openAppIntent
 
 /**
@@
     override fun notifyFinished(finished: PomodoroPhase, next: PomodoroPhase) = show(
         NOTIFICATION_FINISHED,
         builder(CHANNEL_FINISHED)
-            .setContentTitle(context.getString(R.string.finished_title, finished.title()))
-            .setContentText(context.getString(R.string.finished_next, next.title()))
+            .setContentTitle(context.localized().getString(R.string.finished_title, finished.title()))
+            .setContentText(context.localized().getString(R.string.finished_next, next.title()))
             .setPriority(NotificationCompat.PRIORITY_HIGH)
             .setDefaults(NotificationCompat.DEFAULT_ALL)
             .setAutoCancel(true),
@@
         if (notifications.areNotificationsEnabled()) notifications.notify(id, builder.build())
     }
 
-    private fun PomodoroPhase.title(): String = context.getString(
+    private fun PomodoroPhase.title(): String = context.localized().getString(
         when (this) {
             PomodoroPhase.Focus -> R.string.phase_focus
             PomodoroPhase.ShortBreak -> R.string.phase_short_break
```

`androidApp/src/main/kotlin/com/king/kalarm/alarm/RingingActivity.kt`
```diff
@@
 import androidx.compose.runtime.LaunchedEffect
 import androidx.compose.runtime.getValue
 import androidx.lifecycle.compose.collectAsStateWithLifecycle
+import com.king.kalarm.core.i18n.LanguageStore
+import com.king.kalarm.core.i18n.ProvideAppLocale
 import com.king.kalarm.features.alarm.ui.RingingScreen
 import org.koin.android.ext.android.inject
 
 /** Màn hình báo thức, hiện được trên màn hình khóa. */
 class RingingActivity : ComponentActivity() {
     private val ringing: RingingState by inject()
+    private val language: LanguageStore by inject()
 
     override fun onCreate(savedInstanceState: Bundle?) {
         enableEdgeToEdge()
@@
             // Service đã dừng (tắt từ thông báo chẳng hạn) thì đóng màn hình.
             LaunchedEffect(alarm) { if (alarm == null) finish() }
             alarm?.let {
-                RingingScreen(
-                    label = it.label,
-                    onDismiss = { send(AlarmRingService.ACTION_DISMISS) },
-                    onSnooze = { send(AlarmRingService.ACTION_SNOOZE) },
-                )
+                ProvideAppLocale(language.get()) {
+                    RingingScreen(
+                        label = it.label,
+                        onDismiss = { send(AlarmRingService.ACTION_DISMISS) },
+                        onSnooze = { send(AlarmRingService.ACTION_SNOOZE) },
+                    )
+                }
             }
         }
     }
```


## 5. Khai báo ngôn ngữ với hệ thống

**Kiến thức:** `generateLocaleConfig` quét các thư mục `values-xx` và sinh danh sách ngôn ngữ, để app xuất hiện trong *Cài đặt → Hệ thống → Ngôn ngữ → Ngôn ngữ của ứng dụng* (Android 13+). `resources.properties` cho biết `values/` là tiếng gì.

Tạo `androidApp/src/main/res/resources.properties`:
```properties
unqualifiedResLocale=en-US
```

`androidApp/build.gradle.kts`
```diff
@@
         sourceCompatibility = JavaVersion.VERSION_11
         targetCompatibility = JavaVersion.VERSION_11
     }
+    androidResources {
+        // Sinh danh sách ngôn ngữ cho màn Cài đặt của Android 13+.
+        generateLocaleConfig = true
+    }
     buildFeatures {
         compose = true
     }
```


## 6. Màn Profile và `App()`

**Kiến thức**
- **State hoisting:** `ProfileScreen` chỉ nhận `selected` và báo `onSelect`, không tự lưu. `App()` giữ trạng thái. Nhờ vậy xem trước được bằng `@Preview`.
- `mutableStateOf`: đổi giá trị thì Compose vẽ lại, giống `setState`.
- Tên "English", "Tiếng Việt" **không dịch**, để người lỡ chọn nhầm vẫn tìm về được.
- **Trợ năng:** `selectable` + `Role.RadioButton` cho cả hàng bấm được và TalkBack đọc đúng.

Tạo `shared/src/commonMain/kotlin/com/king/kalarm/features/profile/ui/ProfileScreen.kt`:
```kotlin
package com.king.kalarm.features.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.king.kalarm.core.i18n.AppLanguage
import com.king.kalarm.core.ui.KalarmTheme
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.language_system
import kalarm.shared.generated.resources.language_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun ProfileScreen(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(Res.string.language_title), style = MaterialTheme.typography.titleLarge)
        AppLanguage.entries.forEach { language ->
            // Cả hàng bấm được, không chỉ nút tròn.
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(
                    selected = language == selected,
                    onClick = { onSelect(language) },
                    role = Role.RadioButton,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = language == selected, onClick = null)
                Text(language.title(), Modifier.padding(start = 12.dp))
            }
        }
    }
}

// Tên ngôn ngữ viết bằng chính ngôn ngữ đó, để người lỡ chọn nhầm vẫn tìm về được.
@Composable
private fun AppLanguage.title(): String = when (this) {
    AppLanguage.System -> stringResource(Res.string.language_system)
    AppLanguage.English -> "English"
    AppLanguage.Vietnamese -> "Tiếng Việt"
}

@Preview
@Composable
private fun ProfileScreenPreview() = KalarmTheme { ProfileScreen(AppLanguage.System, onSelect = {}) }
```

Thay toàn bộ `shared/src/commonMain/kotlin/com/king/kalarm/App.kt` (dòng `Profile()` đang viết dở được hoàn thiện ở đây):
```kotlin
package com.king.kalarm

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.king.kalarm.TabIcon.Vector
import com.king.kalarm.core.i18n.LanguageStore
import com.king.kalarm.core.i18n.ProvideAppLocale
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.alarm.ui.AlarmScreen
import com.king.kalarm.features.focus_tracking.ui.FocusTrackingScreen
import com.king.kalarm.features.pomodoro.ui.PomodoroScreen
import com.king.kalarm.features.profile.ui.ProfileScreen
import com.king.kalarm.features.rewards.ui.RewardsScreen
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.ic_alarm
import kalarm.shared.generated.resources.ic_timer
import kalarm.shared.generated.resources.tab_alarm
import kalarm.shared.generated.resources.tab_focus_tracking
import kalarm.shared.generated.resources.tab_pomodoro
import kalarm.shared.generated.resources.tab_profile
import kalarm.shared.generated.resources.tab_rewards
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class Tab(val title: StringResource, val icon: TabIcon) {
    Alarm(Res.string.tab_alarm, TabIcon.Resource(Res.drawable.ic_alarm)),
    Pomodoro(Res.string.tab_pomodoro, TabIcon.Resource(Res.drawable.ic_timer)),
    FocusTracking(Res.string.tab_focus_tracking, Vector(Icons.AutoMirrored.Rounded.ShowChart)),
    Rewards(Res.string.tab_rewards, Vector(Icons.Rounded.EmojiEvents)),
    Profile(Res.string.tab_profile, Vector(Icons.Rounded.Person)),
}

private sealed interface TabIcon {
    data class Resource(val icon: DrawableResource) : TabIcon
    data class Vector(val icon: ImageVector) : TabIcon
}

/** Gốc của giao diện, dùng chung cho Android và iOS. */
@Composable
fun App() {
    val languageStore = koinInject<LanguageStore>()
    var language by remember { mutableStateOf(languageStore.get()) }
    // remember: giữ giá trị giữa các lần vẽ lại. Saveable: giữ cả khi xoay màn hình.
    // Khai báo ngoài ProvideAppLocale để đổi ngôn ngữ không nhảy về tab đầu.
    var tab by rememberSaveable { mutableStateOf(Tab.Alarm) }

    ProvideAppLocale(language) {
        KalarmTheme {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        Tab.entries.forEach { item ->
                            NavigationBarItem(
                                selected = tab == item,
                                onClick = { tab = item },
                                // Nhãn chữ bên dưới đã mô tả đủ nên icon không cần mô tả riêng.
                                icon = { TabIconView(item.icon) },
                                label = { Text(stringResource(item.title)) },
                            )
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                    when (tab) {
                        Tab.Alarm -> AlarmScreen()
                        Tab.Pomodoro -> PomodoroScreen()
                        Tab.FocusTracking -> FocusTrackingScreen()
                        Tab.Rewards -> RewardsScreen()
                        Tab.Profile -> ProfileScreen(language) {
                            languageStore.set(it)
                            language = it
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconView(icon: TabIcon) {
    when (icon) {
        is TabIcon.Resource -> {
            Icon(
                painter = painterResource(icon.icon),
                contentDescription = null,
            )
        }

        is TabIcon.Vector -> {
            Icon(
                imageVector = icon.icon,
                contentDescription = null,
            )
        }
    }
}
```


## 7. Test chống thiếu bản dịch

**Kiến thức:** thiếu khóa trong `values-vi` thì app không lỗi, chỉ lặng lẽ hiện tiếng Anh. Test này biến lỗi im lặng thành lỗi nhìn thấy, và nên chạy trong CI.

Tạo `shared/src/androidHostTest/kotlin/com/king/kalarm/TranslationTest.kt`:
```kotlin
package com.king.kalarm

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Mỗi bản dịch phải có đủ khóa và đúng tham số (%1$d, %1$s) như bản mặc định. */
class TranslationTest {
    // Thư mục làm việc khi chạy test là module shared.
    private val resourceFolders = listOf("src/commonMain/composeResources", "../androidApp/src/main/res")
    private val entry = Regex("""<(string|plurals) name="(\w+)"([^>]*)>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL)
    private val placeholder = Regex("""%\d\$[ds]""")

    private fun read(file: File): Map<String, Set<String>> = entry.findAll(file.readText())
        .filterNot { "translatable=\"false\"" in it.groupValues[3] }
        .associate { match ->
            match.groupValues[2] to placeholder.findAll(match.groupValues[4]).map { it.value }.toSet()
        }

    @Test
    fun vietnameseMatchesDefault() {
        resourceFolders.forEach { folder ->
            val default = read(File("$folder/values/strings.xml"))
            val vietnamese = read(File("$folder/values-vi/strings.xml"))
            assertEquals(default, vietnamese, folder)
        }
    }
}
```

Chạy (`--rerun` vì Gradle không biết test này đọc file trong `androidApp`):

```bash
./gradlew :shared:testAndroidHostTest --rerun
```

## 8. Phần iOS tối thiểu (bắt buộc để iOS còn biên dịch)

Bài này chỉ làm Android, nhưng code nằm trong module dùng chung: đã có `expect` thì iOS phải có `actual`. Tạo `shared/src/iosMain/kotlin/com/king/kalarm/core/i18n/I18n.ios.kt`:
```kotlin
package com.king.kalarm.core.i18n

import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

// shortcut: iOS chưa hỗ trợ chọn ngôn ngữ và định dạng theo vùng; làm khi phát hành iOS.
class IosLanguageStore : LanguageStore {
    override fun get() = AppLanguage.System
    override fun set(language: AppLanguage) = Unit
}

@Composable
actual fun ProvideAppLocale(language: AppLanguage, content: @Composable () -> Unit) = content()

@Composable
actual fun LocalTime.format(): String = toString()

@Composable
actual fun LocalDate.format(): String = toString()
```

Và đăng ký với Koin:

`shared/src/iosMain/kotlin/com/king/kalarm/di/IosModule.kt`
```diff
@@
 
 import com.king.kalarm.core.data.createDatabase
 import com.king.kalarm.core.data.createPreferences
+import com.king.kalarm.core.i18n.IosLanguageStore
+import com.king.kalarm.core.i18n.LanguageStore
 import com.king.kalarm.features.alarm.domain.model.Alarm
 import com.king.kalarm.features.alarm.domain.system.AlarmScheduler
 import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
@@
 val iosModule = module {
     single { createDatabase() }
     single { createPreferences() }
+    single<LanguageStore> { IosLanguageStore() }
     single<AlarmScheduler> { UnsupportedAlarmScheduler() }
     single<PomodoroReminder> { SilentPomodoroReminder() }
 }
```


Trên iOS, chữ sẽ theo ngôn ngữ máy, nút chọn trong Profile chưa có tác dụng, ngày giờ hiện dạng `2026-12-30`, `07:30`.

## 9. Build và tự kiểm tra

```bash
./gradlew :androidApp:assembleDebug
```

Nếu Terminal báo không tìm thấy Java, đặt `JAVA_HOME` trỏ vào Java đi kèm Studio:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

Danh sách thử trên máy:
- [ ] Profile: chọn Tiếng Việt, English, Theo hệ thống. Chữ đổi ngay, vẫn ở tab Profile.
- [ ] Đóng hẳn app, mở lại: lựa chọn còn nguyên.
- [ ] Đặt báo thức và chạy Pomodoro: thông báo đúng ngôn ngữ.
- [ ] Android 13+: đổi trong Cài đặt máy, app đổi theo.
- [ ] Android 12 trở xuống: đổi trong app, thông báo cũng đổi.
- [ ] Đổi giờ 24h sang 12h: giờ báo thức đổi theo.

Thông báo đồng hồ đếm ngược **đang hiện sẵn** giữ ngôn ngữ cũ cho đến khi được cập nhật lại.

## Thêm ngôn ngữ mới (ví dụ tiếng Nhật)

1. Thêm `values-ja/strings.xml` ở cả hai nơi.
2. Thêm `Japanese("ja")` vào `AppLanguage` và tên của nó trong `ProfileScreen`.
3. Thêm thư mục mới vào `TranslationTest`.
