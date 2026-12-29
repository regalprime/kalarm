package com.king.kalarm.features.focus_tracking.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.core.ui.KalarmTheme
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.history_empty
import kalarm.shared.generated.resources.history_finished_at
import kalarm.shared.generated.resources.history_summary
import kalarm.shared.generated.resources.history_today
import kalarm.shared.generated.resources.history_total
import kalarm.shared.generated.resources.history_yesterday
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun FocusTrackingScreen(viewModel: FocusTrackingViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FocusTrackingContent(state)
}

@Composable
private fun FocusTrackingContent(state: FocusTrackingUiState) {
    if (state.isLoading) return
    if (state.days.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(Res.string.history_empty), textAlign = TextAlign.Center)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { SummaryCard(state.totalSessions, state.totalMinutes) }
        state.days.forEach { day ->
            item(key = day.date.toString()) { DayHeader(day, state) }
            items(day.items, key = { it.id }) { SessionRow(it) }
        }
    }
}

@Composable
private fun SummaryCard(sessions: Int, minutes: Int) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(Res.string.history_total), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.history_summary, sessions, minutes),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DayHeader(day: HistoryDay, state: FocusTrackingUiState) {
    val name = when (day.date) {
        state.today -> stringResource(Res.string.history_today)
        state.yesterday -> stringResource(Res.string.history_yesterday)
        else -> day.date.toText()
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(Res.string.history_summary, day.items.size, day.totalMinutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SessionRow(item: HistoryItem) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.history_finished_at, item.time.toText()), Modifier.weight(1f))
            Text("${item.minutes}\u2032", style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun LocalTime.toText(): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

private fun LocalDate.toText(): String =
    "${day.toString().padStart(2, '0')}/${(month.ordinal + 1).toString().padStart(2, '0')}/$year"

@Preview(showBackground = true)
@Composable
private fun FocusTrackingPreview() {
    val today = LocalDate(2026, 1, 5)
    KalarmTheme {
        FocusTrackingContent(
            FocusTrackingUiState(
                isLoading = false,
                today = today,
                days = listOf(
                    HistoryDay(today, listOf(HistoryItem(2, LocalTime(10, 5), 25), HistoryItem(1, LocalTime(9, 30), 25))),
                ),
            ),
        )
    }
}
