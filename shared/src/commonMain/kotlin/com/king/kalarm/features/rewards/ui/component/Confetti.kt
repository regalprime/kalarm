package com.king.kalarm.features.rewards.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.random.Random

private val ConfettiColors = listOf(
    Color(0xFFFFD54F), Color(0xFFFF6B6B), Color(0xFF4DD0E1), Color(0xFFB388FF), Color(0xFF81C784),
)

private class Piece(val x: Float, val delay: Float, val drift: Float, val spin: Float, val color: Color)

/** Pháo giấy rơi một lượt từ trên xuống. */
@Composable
internal fun Confetti(modifier: Modifier = Modifier) {
    val pieces = remember {
        List(90) {
            Piece(
                x = Random.nextFloat(),
                delay = Random.nextFloat() * 0.5f,
                drift = Random.nextFloat() - 0.5f,
                spin = 360f + Random.nextFloat() * 720f,
                color = ConfettiColors.random(),
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1.5f, tween(3_000, easing = LinearEasing)) }

    Canvas(modifier.fillMaxSize()) {
        val piece = Size(7.dp.toPx(), 12.dp.toPx())
        pieces.forEach {
            val t = progress.value - it.delay
            if (t !in 0f..1f) return@forEach
            val position = Offset((it.x + it.drift * t * 0.3f) * size.width, t * (size.height + 40.dp.toPx()) - 20.dp.toPx())
            rotate(it.spin * t, position) { drawRect(it.color, position, piece) }
        }
    }
}
