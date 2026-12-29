package com.king.kalarm.features.pomodoro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.pomodoro.domain.model.PomodoroPhase
import com.king.kalarm.features.pomodoro.ui.component.PomodoroSettingsDialog
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.ic_tune
import kalarm.shared.generated.resources.pause
import kalarm.shared.generated.resources.phase_focus
import kalarm.shared.generated.resources.phase_long_break
import kalarm.shared.generated.resources.phase_short_break
import kalarm.shared.generated.resources.reset
import kalarm.shared.generated.resources.resume
import kalarm.shared.generated.resources.session_progress
import kalarm.shared.generated.resources.settings
import kalarm.shared.generated.resources.skip
import kalarm.shared.generated.resources.start
import kalarm.shared.generated.resources.today_stats
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Phần "có trạng thái": lấy ViewModel, nối dữ liệu và hành động vào phần vẽ. */
@Composable
fun PomodoroScreen(viewModel: PomodoroViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }

    PomodoroContent(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenSettings = { showSettings = true },
    )

    if (showSettings) {
        PomodoroSettingsDialog(
            initial = state.settings,
            onDismiss = { showSettings = false },
            onSave = {
                viewModel.onEvent(PomodoroEvent.SettingsSaved(it))
                showSettings = false
            },
        )
    }
}

/** Phần "không trạng thái": nhận dữ liệu, vẽ ra. Nhờ vậy xem trước được bằng @Preview. */
@Composable
private fun PomodoroContent(
    state: PomodoroUiState,
    onEvent: (PomodoroEvent) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        IconButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.End)) {
            Icon(painterResource(Res.drawable.ic_tune), stringResource(Res.string.settings))
        }

        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.size(280.dp),
                strokeWidth = 10.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.phase.title(), style = MaterialTheme.typography.titleLarge)
                Text(state.remaining.toClockText(), style = MaterialTheme.typography.displayLarge)
                Text(
                    stringResource(
                        Res.string.session_progress,
                        state.completedFocus,
                        state.settings.sessionsBeforeLongBreak,
                    ),
                )
            }
        }

        Button(onClick = { onEvent(PomodoroEvent.StartPauseClicked) }) {
            Text(
                stringResource(
                    when {
                        state.isRunning -> Res.string.pause
                        state.isPaused -> Res.string.resume
                        else -> Res.string.start
                    },
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { onEvent(PomodoroEvent.ResetClicked) }, enabled = state.isRunning || state.isPaused) {
                Text(stringResource(Res.string.reset))
            }
            OutlinedButton(onClick = { onEvent(PomodoroEvent.SkipClicked) }) { Text(stringResource(Res.string.skip)) }
        }
        Text(stringResource(Res.string.today_stats, state.today.sessions, state.today.minutes))
    }
}

@Composable
private fun PomodoroPhase.title(): String = stringResource(
    when (this) {
        PomodoroPhase.Focus -> Res.string.phase_focus
        PomodoroPhase.ShortBreak -> Res.string.phase_short_break
        PomodoroPhase.LongBreak -> Res.string.phase_long_break
    },
)

@Preview
@Composable
private fun PomodoroContentPreview() {
    KalarmTheme {
        PomodoroContent(
            state = PomodoroUiState(isRunning = true, remaining = 12.minutes, progress = 0.48f),
            onEvent = {}, onOpenSettings = {},
        )
    }
}
