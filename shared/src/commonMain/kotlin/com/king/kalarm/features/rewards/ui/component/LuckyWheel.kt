package com.king.kalarm.features.rewards.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.flow.drop

/** ĐẦU VÀO của vòng quay: mỗi phần tử là một ô. */
data class WheelPrize(
    val label: String,
    val emoji: String,
    val color: Color,
)

/** Trạng thái quay, để bên ngoài (ví dụ nút "Quay ngay") cũng ra lệnh được. */
@Stable
class LuckyWheelState {
    internal val rotation = Animatable(0f)

    var isSpinning by mutableStateOf(false)
        private set

    /**
     * Quay và trả về ĐẦU RA: phần thưởng kim chỉ vào khi dừng.
     * Trả về null nếu đang quay dở (bấm hai lần không quay chồng).
     */
    suspend fun spin(prizes: List<WheelPrize>): WheelPrize? {
        if (isSpinning) return null
        isSpinning = true
        try {
            // Bỏ số vòng đã quay để con số không phình mãi và mất độ chính xác.
            rotation.snapTo(rotation.value.mod(360f))
            val target = targetRotation(
                current = rotation.value,
                index = Random.nextInt(prizes.size), // mọi ô có cơ hội bằng nhau
                count = prizes.size,
                offset = 0.15f + Random.nextFloat() * 0.7f, // không dừng sát vạch
                turns = 6,
            )
            // Đường cong: vọt nhanh lúc đầu, chậm dần rất lâu ở cuối cho hồi hộp.
            rotation.animateTo(target, tween(5_000, easing = CubicBezierEasing(0.12f, 0.75f, 0.1f, 1f)))
            return prizes[segmentAt(rotation.value, prizes.size)]
        } finally {
            isSpinning = false
        }
    }
}

private val Gold = Color(0xFFFFD54F)
private val GoldDark = Color(0xFFB8860B)
private val GoldLight = Color(0xFFFFF3C4)
private const val BULBS = 24

/**
 * Vòng quay may mắn.
 *
 * @param prizes đầu vào, ít nhất 2 phần tử. Đẹp nhất là 4 đến 12.
 * @param onSpinClick người dùng bấm nút giữa; bên gọi quyết định có quay không.
 */
@Composable
fun LuckyWheel(
    prizes: List<WheelPrize>,
    state: LuckyWheelState,
    centerText: String,
    onSpinClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    require(prizes.size >= 2) { "Vòng quay cần ít nhất 2 phần thưởng" }
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current

    // Rung nhẹ mỗi lần kim bước sang ô mới.
    LaunchedEffect(state, prizes.size) {
        snapshotFlow { segmentAt(state.rotation.value, prizes.size) }
            .drop(1)
            .collect { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }

    // Đèn viền chạy đuổi; khi đang quay thì chạy nhanh hơn.
    val lights = rememberInfiniteTransition()
    val blink by lights.animateFloat(
        initialValue = 0f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            tween(if (state.isSpinning) 240 else 1_200, easing = LinearEasing),
            RepeatMode.Restart,
        ),
    )

    val description = prizes.joinToString { it.label }
    Box(
        modifier = modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        // Lớp 1: quầng sáng, viền vàng, đèn (đứng yên).
        Canvas(Modifier.fillMaxSize()) { drawRim(lit = blink.toInt()) }
        // Lớp 2: đĩa phần thưởng. Đọc rotation bên trong graphicsLayer nên khi quay
        // Compose chỉ xoay lớp đã vẽ, không vẽ lại từng ô mỗi khung hình.
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = state.rotation.value }) {
            drawDisc(prizes, textMeasurer)
        }
        // Lớp 3: kim chỉ, khẽ bật mỗi khi chạm vạch.
        Canvas(Modifier.fillMaxSize()) {
            val step = 360f / prizes.size
            val passed = (-state.rotation.value).mod(step) / step // 1 ngay sau khi qua vạch
            val kick = if (state.isSpinning && passed > 0.7f) -(passed - 0.7f) * 60f else 0f
            drawPointer(kick)
        }
        // Lớp 4: nút giữa.
        Box(
            modifier = Modifier
                .size(84.dp)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .clickable(enabled = !state.isSpinning, role = Role.Button, onClick = onSpinClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brush.verticalGradient(listOf(GoldLight, Gold, GoldDark)))
                drawCircle(
                    Brush.verticalGradient(listOf(Color(0xFFFF6B6B), Color(0xFFB71C4A))),
                    radius = size.minDimension / 2 - 7.dp.toPx(),
                )
            }
            Text(centerText, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** Bán kính đĩa quay; phần còn lại dành cho viền. */
private val DrawScope.discRadius: Float get() = size.minDimension / 2 * 0.87f

/** Điểm cách tâm [radius], theo góc [degrees] tính từ đỉnh, chiều kim đồng hồ. */
private fun DrawScope.polar(radius: Float, degrees: Float): Offset {
    val radians = (degrees - 90f) * PI.toFloat() / 180f
    return center + Offset(cos(radians), sin(radians)) * radius
}

private fun DrawScope.drawRim(lit: Int) {
    val outer = size.minDimension / 2 * 0.96f
    val glow = size.minDimension / 2
    drawCircle(Brush.radialGradient(0.85f to Gold.copy(alpha = 0.55f), 1f to Color.Transparent, radius = glow), glow)
    drawCircle(Brush.sweepGradient(listOf(GoldDark, GoldLight, Gold, GoldDark, GoldLight, Gold, GoldDark)), outer)
    drawCircle(Color(0xFF5A1A4E), (outer + discRadius) / 2 + (outer - discRadius) * 0.32f)

    val bulbRadius = (outer - discRadius) * 0.2f
    repeat(BULBS) { i ->
        val position = polar((outer + discRadius) / 2, i * 360f / BULBS)
        val on = i % 2 == lit % 2
        if (on) drawCircle(GoldLight.copy(alpha = 0.35f), bulbRadius * 2f, position)
        drawCircle(if (on) Color.White else Color(0xFFC9A24A), bulbRadius, position)
    }
}

private fun DrawScope.drawDisc(prizes: List<WheelPrize>, textMeasurer: TextMeasurer) {
    val radius = discRadius
    val sweep = 360f / prizes.size
    val topLeft = center - Offset(radius, radius)
    val box = Size(radius * 2, radius * 2)

    prizes.forEachIndexed { i, prize ->
        // drawArc tính góc 0 ở hướng 3 giờ, nên trừ 90 để ô 0 bắt đầu từ đỉnh.
        drawArc(
            brush = Brush.radialGradient(
                0f to lerpToWhite(prize.color, 0.45f),
                1f to prize.color,
                center = center,
                radius = radius,
            ),
            startAngle = i * sweep - 90f,
            sweepAngle = sweep,
            useCenter = true,
            topLeft = topLeft,
            size = box,
        )
    }
    repeat(prizes.size) { i ->
        drawLine(GoldLight, center, polar(radius, i * sweep), strokeWidth = 2.dp.toPx())
        drawCircle(Color.White, 3.5.dp.toPx(), polar(radius - 6.dp.toPx(), i * sweep))
    }

    // Chữ nhỏ dần khi nhiều ô để không đè nhau.
    val fontSize = (radius * (if (prizes.size > 8) 0.068f else 0.077f)).toSp()
    prizes.forEachIndexed { i, prize ->
        // Xoay canvas cho trục ngang trỏ vào giữa ô, rồi viết chữ như bình thường.
        rotate(i * sweep + sweep / 2 - 90f, center) {
            val emoji = textMeasurer.measure(prize.emoji, TextStyle(fontSize = fontSize * 1.35f))
            val emojiLeft = center.x + radius * 0.93f - emoji.size.width
            drawText(emoji, topLeft = Offset(emojiLeft, center.y - emoji.size.height / 2))

            val maxWidth = (emojiLeft - center.x - radius * 0.28f).toInt().coerceAtLeast(1)
            val label = textMeasurer.measure(
                prize.label,
                TextStyle(color = Color.White, fontSize = fontSize, fontWeight = FontWeight.Bold),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = maxWidth),
            )
            drawText(label, topLeft = Offset(emojiLeft - label.size.width - 4.dp.toPx(), center.y - label.size.height / 2))
        }
    }
    drawCircle(Gold, radius, style = Stroke(3.dp.toPx()))
}

private fun DrawScope.drawPointer(kick: Float) {
    val width = size.minDimension * 0.09f
    val height = size.minDimension * 0.115f
    val pivot = Offset(center.x, width / 2)
    val path = Path().apply {
        moveTo(pivot.x - width / 2, pivot.y)
        quadraticTo(pivot.x, pivot.y - width * 0.7f, pivot.x + width / 2, pivot.y)
        lineTo(pivot.x, height)
        close()
    }
    rotate(kick, pivot) {
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFF8A80), Color(0xFFD50032)), endY = height))
        drawPath(path, GoldLight, style = Stroke(3.dp.toPx()))
        drawCircle(GoldLight, width * 0.16f, pivot)
    }
}

private fun lerpToWhite(color: Color, amount: Float): Color =
    androidx.compose.ui.graphics.lerp(color, Color.White, amount)
