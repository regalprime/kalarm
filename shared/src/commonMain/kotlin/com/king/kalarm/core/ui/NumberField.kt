package com.king.kalarm.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.allowed_range
import org.jetbrains.compose.resources.stringResource

/** Đổi chữ thành số trong khoảng cho phép; null nếu không hợp lệ. */
fun String.toIntIn(range: IntRange): Int? = toIntOrNull()?.takeIf { it in range }

/** Ô nhập số. Giữ text dạng String để người dùng có thể xóa trắng rồi gõ lại. */
@Composable
fun NumberField(
    label: String,
    text: String,
    range: IntRange,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        isError = text.toIntIn(range) == null,
        supportingText = { Text(stringResource(Res.string.allowed_range, range.first, range.last)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
}
