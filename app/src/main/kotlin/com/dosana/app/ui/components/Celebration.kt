package com.dosana.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.dosana.app.ui.theme.AppTheme
import kotlin.random.Random

private class Confetti(
    val originX: Float,
    val originY: Float,
    val vx: Float,
    val vy: Float,
    val spin: Float,
    val width: Float,
    val height: Float,
    val colorIndex: Int,
)

/**
 * Lluvia breve de papel picado. Se dispara cada vez que [trigger] aumenta (0 = nunca).
 * Se dibuja sobre el contenido del contenedor y no intercepta toques.
 */
@Composable
fun ConfettiBurst(trigger: Int, modifier: Modifier = Modifier) {
    // Con "Quitar animaciones" no hay papel picado (la tarjeta igual muestra el mensaje de logro).
    if (AppTheme.reduceMotion) return
    val progress = remember { Animatable(1f) }
    val pieces =
        remember(trigger) {
            val random = Random(trigger * 7919 + 17)
            List(72) {
                Confetti(
                    originX = 0.5f + (random.nextFloat() - 0.5f) * 0.3f,
                    originY = 0.45f,
                    vx = (random.nextFloat() - 0.5f) * 1.3f,
                    vy = -0.5f - random.nextFloat() * 0.9f,
                    spin = (random.nextFloat() - 0.5f) * 4f,
                    width = 5f + random.nextFloat() * 5f,
                    height = 8f + random.nextFloat() * 6f,
                    colorIndex = random.nextInt(0, 64),
                )
            }
        }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 1900, easing = LinearEasing))
        }
    }
    val colors = AppTheme.status.pillColors + Color.White
    Canvas(modifier) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val alpha = if (t < 0.7f) 1f else (1f - t) / 0.3f
        pieces.forEach { p ->
            val x = size.width * (p.originX + p.vx * t)
            // Sube con su impulso inicial y cae por "gravedad".
            val y = size.height * (p.originY + p.vy * t + 1.6f * t * t)
            val w = p.width.dp.toPx()
            val h = p.height.dp.toPx()
            rotate(p.spin * 360f * t, pivot = Offset(x, y)) {
                drawRect(
                    colors[p.colorIndex % colors.size].copy(alpha = alpha),
                    topLeft = Offset(x - w / 2, y - h / 2),
                    size = Size(w, h),
                )
            }
        }
    }
}
