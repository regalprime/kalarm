package com.king.kalarm.features.rewards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.king.kalarm.core.ui.KalarmTheme
import com.king.kalarm.features.rewards.ui.component.Confetti
import com.king.kalarm.features.rewards.ui.component.LuckyWheel
import com.king.kalarm.features.rewards.ui.component.LuckyWheelState
import com.king.kalarm.features.rewards.ui.component.WheelPrize
import kalarm.shared.generated.resources.Res
import kalarm.shared.generated.resources.wheel_again
import kalarm.shared.generated.resources.wheel_close
import kalarm.shared.generated.resources.wheel_hub
import kalarm.shared.generated.resources.wheel_spin
import kalarm.shared.generated.resources.wheel_spinning
import kalarm.shared.generated.resources.wheel_subtitle
import kalarm.shared.generated.resources.wheel_title
import kalarm.shared.generated.resources.wheel_won
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Danh sách mẫu. Sửa ở đây để đổi phần thưởng. */
private val SamplePrizes = listOf(
    WheelPrize("Trà sữa", "🧋", Color(0xFFE91E63)),
    WheelPrize("Xem phim", "🎬", Color(0xFF7E57C2)),
    WheelPrize("Ngủ nướng", "😴", Color(0xFF3F51B5)),
    WheelPrize("Chơi game", "🎮", Color(0xFF0097A7)),
    WheelPrize("Đi dạo", "🚶", Color(0xFF2E7D32)),
    WheelPrize("Ăn vặt", "🍿", Color(0xFFEF6C00)),
    WheelPrize("Đọc truyện", "📚", Color(0xFF8D6E63)),
    WheelPrize("Quà bất ngờ", "🎁", Color(0xFFD32F2F)),
)

/**
 * Màn hình Rewards.
 *
 * @param prizes đầu vào: các ô trên vòng quay.
 * @param onResult đầu ra: được gọi mỗi khi vòng quay dừng, kèm phần thưởng trúng.
 */
@Composable
fun RewardsScreen(
    prizes: List<WheelPrize> = SamplePrizes,
    onResult: (WheelPrize) -> Unit = {},
) {
    val wheel = remember { LuckyWheelState() }
    val scope = rememberCoroutineScope()
    var won by remember { mutableStateOf<WheelPrize?>(null) }

    val spin: () -> Unit = {
        won = null
        scope.launch {
            wheel.spin(prizes)?.let {
                won = it
                onResult(it)
            }
        }
    }

    // Nền tối cố định để vàng và đèn nổi bật ở cả chế độ sáng lẫn tối.
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A1C71), Color(0xFF12082B))))) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text(
                stringResource(Res.string.wheel_title),
                color = Color(0xFFFFD54F),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Text(stringResource(Res.string.wheel_subtitle), color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center)
            LuckyWheel(
                prizes = prizes,
                state = wheel,
                centerText = stringResource(Res.string.wheel_hub),
                onSpinClick = spin,
                modifier = Modifier.widthIn(max = 420.dp),
            )
            Button(
                onClick = spin,
                enabled = !wheel.isSpinning,
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFD54F),
                    contentColor = Color(0xFF3A1C00),
                    disabledContainerColor = Color.White.copy(alpha = 0.15f),
                    disabledContentColor = Color.White.copy(alpha = 0.6f),
                ),
            ) {
                val text = if (wheel.isSpinning) Res.string.wheel_spinning else Res.string.wheel_spin
                Text(stringResource(text), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    won?.let { prize -> PrizeDialog(prize, onDismiss = { won = null }, onSpinAgain = spin) }
}

@Composable
private fun PrizeDialog(prize: WheelPrize, onDismiss: () -> Unit, onSpinAgain: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Card(Modifier.padding(32.dp).widthIn(max = 360.dp), shape = RoundedCornerShape(28.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(Res.string.wheel_won), style = MaterialTheme.typography.titleMedium)
                    Text(prize.emoji, fontSize = 72.sp)
                    Text(
                        prize.label,
                        color = prize.color,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onSpinAgain, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.wheel_again))
                    }
                    TextButton(onClick = onDismiss) { Text(stringResource(Res.string.wheel_close)) }
                }
            }
            // Vẽ sau cùng để pháo giấy rơi phía trên thẻ; Canvas không chặn thao tác chạm.
            Confetti()
        }
    }
}

@Preview
@Composable
private fun RewardsScreenPreview() = KalarmTheme { RewardsScreen() }
