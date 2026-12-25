package com.king.kalarm.features.alarm.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.king.kalarm.features.alarm.domain.SNOOZE_DURATION
import com.king.kalarm.core.ui.KalarmTheme
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.dismiss
import kalarm.shared.generated.resources.ringing_title
import kalarm.shared.generated.resources.snooze
import org.jetbrains.compose.resources.stringResource

/** Màn hình khi chuông đang reo. Nút to để bấm được lúc còn ngái ngủ. */
@Composable
fun RingingScreen(label: String, onDismiss: () -> Unit, onSnooze: () -> Unit) {
    KalarmTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.safeDrawingPadding().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            ) {
                Text(stringResource(Res.string.ringing_title), style = MaterialTheme.typography.displayMedium)
                Text(label, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Button(onDismiss, Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                    Text(stringResource(Res.string.dismiss), style = MaterialTheme.typography.titleLarge)
                }
                OutlinedButton(onSnooze, Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                    Text(stringResource(Res.string.snooze, SNOOZE_DURATION.inWholeMinutes.toInt()))
                }
            }
        }
    }
}

@Preview
@Composable
private fun RingingScreenPreview() = RingingScreen("Ngủ trưa", onDismiss = {}, onSnooze = {})
