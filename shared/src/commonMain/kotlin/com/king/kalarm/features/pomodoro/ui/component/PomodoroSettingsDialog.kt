package com.king.kalarm.features.pomodoro.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.king.kalarm.core.ui.NumberField
import com.king.kalarm.core.ui.toIntIn
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings.Companion.MINUTES_RANGE
import com.king.kalarm.features.pomodoro.domain.model.PomodoroSettings.Companion.SESSIONS_RANGE
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.auto_start
import kalarm.shared.generated.resources.cancel
import kalarm.shared.generated.resources.focus_minutes
import kalarm.shared.generated.resources.long_break_minutes
import kalarm.shared.generated.resources.save
import kalarm.shared.generated.resources.sessions_before_long
import kalarm.shared.generated.resources.settings
import kalarm.shared.generated.resources.short_break_minutes
import org.jetbrains.compose.resources.stringResource

@Composable
fun PomodoroSettingsDialog(
    initial: PomodoroSettings,
    onDismiss: () -> Unit,
    onSave: (PomodoroSettings) -> Unit,
) {
    // Bản nháp chỉ tồn tại trong hộp thoại; bấm Lưu mới gửi ra ngoài.
    var focus by rememberSaveable { mutableStateOf(initial.focusMinutes.toString()) }
    var shortBreak by rememberSaveable { mutableStateOf(initial.shortBreakMinutes.toString()) }
    var longBreak by rememberSaveable { mutableStateOf(initial.longBreakMinutes.toString()) }
    var sessions by rememberSaveable { mutableStateOf(initial.sessionsBeforeLongBreak.toString()) }
    var autoStart by rememberSaveable { mutableStateOf(initial.autoStartNext) }

    // null nếu có ô nào sai; khi đó nút Lưu bị khóa.
    val draft = run {
        PomodoroSettings(
            focusMinutes = focus.toIntIn(MINUTES_RANGE) ?: return@run null,
            shortBreakMinutes = shortBreak.toIntIn(MINUTES_RANGE) ?: return@run null,
            longBreakMinutes = longBreak.toIntIn(MINUTES_RANGE) ?: return@run null,
            sessionsBeforeLongBreak = sessions.toIntIn(SESSIONS_RANGE) ?: return@run null,
            autoStartNext = autoStart,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.settings)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                NumberField(stringResource(Res.string.focus_minutes), focus, MINUTES_RANGE, { focus = it })
                NumberField(stringResource(Res.string.short_break_minutes), shortBreak, MINUTES_RANGE, { shortBreak = it })
                NumberField(stringResource(Res.string.long_break_minutes), longBreak, MINUTES_RANGE, { longBreak = it })
                NumberField(stringResource(Res.string.sessions_before_long), sessions, SESSIONS_RANGE, { sessions = it })
                Row(
                    // Cả hàng bấm được, và trình đọc màn hình đọc nó như một công tắc.
                    modifier = Modifier.fillMaxWidth()
                        .toggleable(autoStart, role = Role.Switch) { autoStart = it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.auto_start), Modifier.weight(1f))
                    Switch(checked = autoStart, onCheckedChange = null)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { draft?.let(onSave) }, enabled = draft != null) {
                Text(stringResource(Res.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
        },
    )
}
