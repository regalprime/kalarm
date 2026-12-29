package com.king.kalarm.features.alarm.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.king.kalarm.core.ui.NumberField
import com.king.kalarm.core.ui.toIntIn
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import com.king.kalarm.features.alarm.ui.shortName
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.after_minutes
import kalarm.shared.generated.resources.alarm_add
import kalarm.shared.generated.resources.alarm_edit
import kalarm.shared.generated.resources.label
import kalarm.shared.generated.resources.mode_after
import kalarm.shared.generated.resources.mode_at
import kalarm.shared.generated.resources.save
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

private val NAP_PRESETS = listOf(10, 15, 20, 30, 45, 60, 90)
private val AFTER_RANGE = 1..1440 // tối đa 24 giờ

private enum class Mode { After, At }

/** Bảng thêm/sửa báo thức. [initial] null nghĩa là thêm mới. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditorSheet(
    initial: Alarm?,
    onDismiss: () -> Unit,
    onSave: (label: String, schedule: AlarmSchedule) -> Unit,
) {
    val after = initial?.schedule as? AlarmSchedule.After
    val at = initial?.schedule as? AlarmSchedule.At

    var mode by rememberSaveable { mutableStateOf(if (at != null) Mode.At else Mode.After) }
    var minutesText by rememberSaveable {
        mutableStateOf((after?.duration?.inWholeMinutes ?: 20).toString())
    }
    val timeState = rememberTimePickerState(
        initialHour = at?.time?.hour ?: 6,
        initialMinute = at?.time?.minute ?: 30,
        is24Hour = true,
    )
    // Lưu tên các thứ dạng List<String> vì rememberSaveable chỉ giữ được kiểu đơn giản.
    var dayNames by rememberSaveable { mutableStateOf(at?.repeatDays.orEmpty().map { it.name }) }
    var label by rememberSaveable { mutableStateOf(initial?.label.orEmpty()) }

    val schedule: AlarmSchedule? = when (mode) {
        Mode.After -> minutesText.toIntIn(AFTER_RANGE)?.let { AlarmSchedule.After(it.minutes) }
        Mode.At -> AlarmSchedule.At(
            time = LocalTime(timeState.hour, timeState.minute),
            repeatDays = dayNames.map(DayOfWeek::valueOf).toSet(),
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            // Bỏ mức "mở một nửa": bảng cao, mở nửa chừng sẽ khuất nút Lưu.
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(if (initial == null) Res.string.alarm_add else Res.string.alarm_edit),
                style = MaterialTheme.typography.titleLarge,
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Mode.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = mode == item,
                        onClick = { mode = item },
                        shape = SegmentedButtonDefaults.itemShape(index, Mode.entries.size),
                    ) {
                        Text(stringResource(if (item == Mode.After) Res.string.mode_after else Res.string.mode_at))
                    }
                }
            }
            when (mode) {
                Mode.After -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NAP_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = minutesText == preset.toString(),
                                onClick = { minutesText = preset.toString() },
                                label = { Text(preset.toString()) },
                            )
                        }
                    }
                    NumberField(stringResource(Res.string.after_minutes), minutesText, AFTER_RANGE, { minutesText = it })
                }
                Mode.At -> {
                    TimePicker(timeState)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DayOfWeek.entries.forEach { day ->
                            val selected = day.name in dayNames
                            FilterChip(
                                selected = selected,
                                // Tạo List mới thay vì sửa List cũ, để Compose biết dữ liệu đã đổi.
                                onClick = { dayNames = if (selected) dayNames - day.name else dayNames + day.name },
                                label = { Text(day.shortName()) },
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(Res.string.label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { schedule?.let { onSave(label, it) } },
                enabled = schedule != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(Res.string.save))
            }
        }
    }
}
