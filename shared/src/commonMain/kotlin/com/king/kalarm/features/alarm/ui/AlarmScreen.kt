package com.king.kalarm.features.alarm.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import com.king.kalarm.features.alarm.ui.component.AlarmEditorSheet
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.after_summary
import kalarm.shared.generated.resources.alarm_add
import kalarm.shared.generated.resources.alarm_delete
import kalarm.shared.generated.resources.alarm_empty
import kalarm.shared.generated.resources.alarm_enabled
import kalarm.shared.generated.resources.alarm_off
import kalarm.shared.generated.resources.alarm_unsupported
import kalarm.shared.generated.resources.every_day
import kalarm.shared.generated.resources.fri
import kalarm.shared.generated.resources.ic_add
import kalarm.shared.generated.resources.ic_delete
import kalarm.shared.generated.resources.mon
import kalarm.shared.generated.resources.rings_in_hours
import kalarm.shared.generated.resources.rings_in_minutes
import kalarm.shared.generated.resources.rings_soon
import kalarm.shared.generated.resources.sat
import kalarm.shared.generated.resources.settings
import kalarm.shared.generated.resources.sun
import kalarm.shared.generated.resources.thu
import kalarm.shared.generated.resources.tue
import kalarm.shared.generated.resources.wed
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val NEW_ALARM_ID = 0L

@Composable
fun AlarmScreen(viewModel: AlarmViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // null: đóng; 0: đang thêm mới; số khác: đang sửa báo thức có id đó.
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

    AlarmContent(
        state = state,
        onAdd = { editingId = NEW_ALARM_ID },
        onEdit = { editingId = it.id },
        onEvent = viewModel::onEvent,
    )

    editingId?.let { id ->
        val alarm = state.items.find { it.alarm.id == id }?.alarm
        // Vừa xoay màn hình thì danh sách chưa kịp tải: chờ, đừng mở nhầm form trống.
        if (id == NEW_ALARM_ID || alarm != null) {
            AlarmEditorSheet(
                initial = alarm,
                onDismiss = { editingId = null },
                onSave = { label, schedule ->
                    viewModel.onEvent(AlarmEvent.Saved(id, label, schedule))
                    editingId = null
                },
            )
        }
    }
}

@Composable
private fun AlarmContent(
    state: AlarmUiState,
    onAdd: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onEvent: (AlarmEvent) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        when {
            !state.isSupported -> Message(stringResource(Res.string.alarm_unsupported))
            state.isLoading -> Unit
            state.items.isEmpty() -> Message(stringResource(Res.string.alarm_empty))
            // LazyColumn chỉ dựng các dòng đang nhìn thấy, hợp với danh sách dài.
            else -> LazyColumn(
                // Chừa chỗ phía dưới để nút + không che dòng cuối.
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // key giúp Compose nhận ra dòng nào là dòng nào khi thêm/xóa.
                items(state.items, key = { it.alarm.id }) { item ->
                    AlarmRow(
                        item = item,
                        onClick = { onEdit(item.alarm) },
                        onToggle = { onEvent(AlarmEvent.Toggled(item.alarm, it)) },
                        onDelete = { onEvent(AlarmEvent.Deleted(item.alarm.id)) },
                    )
                }
            }
        }
        if (state.isSupported) {
            FloatingActionButton(
                onClick = onAdd,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            ) {
                Icon(painterResource(Res.drawable.ic_add), stringResource(Res.string.alarm_add))
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AlarmRow(
    item: AlarmItem,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val switchDescription = stringResource(Res.string.alarm_enabled)
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.alarm.schedule.title(), style = MaterialTheme.typography.headlineSmall)
                val days = (item.alarm.schedule as? AlarmSchedule.At)?.repeatDays.orEmpty()
                if (days.isNotEmpty()) Text(days.summary())
                if (item.alarm.label.isNotEmpty()) Text(item.alarm.label)
                Text(
                    item.ringsIn.ringsInText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = item.alarm.isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.semantics { contentDescription = switchDescription },
            )
            IconButton(onClick = onDelete) {
                Icon(painterResource(Res.drawable.ic_delete), stringResource(Res.string.alarm_delete))
            }
        }
    }
}

@Composable
private fun AlarmSchedule.title(): String = when (this) {
    is AlarmSchedule.After -> stringResource(Res.string.after_summary, duration.inWholeMinutes.toInt())
    is AlarmSchedule.At -> time.toText()
}

private fun LocalTime.toText(): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

@Composable
private fun Duration?.ringsInText(): String {
    if (this == null) return stringResource(Res.string.alarm_off)
    val hours = inWholeHours.toInt()
    val minutes = (inWholeMinutes % 60).toInt()
    return when {
        hours > 0 -> stringResource(Res.string.rings_in_hours, hours, minutes)
        minutes > 0 -> stringResource(Res.string.rings_in_minutes, minutes)
        else -> stringResource(Res.string.rings_soon)
    }
}

@Composable
private fun Set<DayOfWeek>.summary(): String =
    if (size == DayOfWeek.entries.size) {
        stringResource(Res.string.every_day)
    } else {
        // stringResource là @Composable; gọi được trong map vì map là hàm inline.
        sorted().map { it.shortName() }.joinToString(" ")
    }

@Composable
internal fun DayOfWeek.shortName(): String = stringResource(
    when (this) {
        DayOfWeek.MONDAY -> Res.string.mon
        DayOfWeek.TUESDAY -> Res.string.tue
        DayOfWeek.WEDNESDAY -> Res.string.wed
        DayOfWeek.THURSDAY -> Res.string.thu
        DayOfWeek.FRIDAY -> Res.string.fri
        DayOfWeek.SATURDAY -> Res.string.sat
        DayOfWeek.SUNDAY -> Res.string.sun
    },
)

@Preview
@Composable
private fun AlarmContentPreview() {
    KalarmTheme {
        AlarmContent(
            state = AlarmUiState(
                isSupported = true,
                isLoading = false,
                items = listOf(
                    AlarmItem(Alarm(1, "Ngủ trưa", AlarmSchedule.After(20.minutes), null), null),
                    AlarmItem(
                        Alarm(2, "", AlarmSchedule.At(LocalTime(6, 30), setOf(DayOfWeek.MONDAY)), null),
                        90.minutes
                    ),
                ),
            ),
            onAdd = {}, onEdit = {}, onEvent = {},
        )
    }
}
