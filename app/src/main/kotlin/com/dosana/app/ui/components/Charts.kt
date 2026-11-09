package com.dosana.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Una serie del gráfico: valores en orden cronológico (null = día sin dato). */
data class ChartSeries(val values: List<Float?>, val color: Color)

/**
 * Gráfico de líneas liviano que se dibuja de izquierda a derecha al aparecer.
 * [bands] marca rangos de referencia (p. ej. presión normal) como franjas suaves.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    minValue: Float? = null,
    maxValue: Float? = null,
    bands: List<Pair<Float, Float>> = emptyList(),
) {
    val all = series.flatMap { s -> s.values.filterNotNull() } + bands.flatMap { listOf(it.first, it.second) }
    if (all.isEmpty()) return
    val low = minValue ?: all.min()
    val high = (maxValue ?: all.max()).let { if (it - low < 1e-3f) low + 1f else it }
    val reveal = remember(series) { Animatable(0f) }
    LaunchedEffect(series) { reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val bandColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)

    Canvas(modifier.fillMaxWidth().height(height)) {
        val pad = 6.dp.toPx()
        val w = size.width
        val h = size.height - pad * 2
        fun y(v: Float) = pad + h - (v - low) / (high - low) * h
        bands.forEach { (from, to) ->
            drawRect(bandColor, topLeft = Offset(0f, y(to)), size = androidx.compose.ui.geometry.Size(w, (y(from) - y(to)).coerceAtLeast(0f)))
        }
        listOf(0f, 0.5f, 1f).forEach { f ->
            val gy = pad + h * f
            drawLine(grid, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
        clipRect(right = w * reveal.value) {
            series.forEach { s ->
                val n = s.values.size
                if (n == 0) return@forEach
                val step = if (n == 1) 0f else w / (n - 1)
                val points = s.values.mapIndexedNotNull { i, v -> v?.let { Offset(if (n == 1) w / 2 else i * step, y(it)) } }
                if (points.size >= 2) {
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    val fill = Path().apply {
                        addPath(path)
                        lineTo(points.last().x, pad + h)
                        lineTo(points.first().x, pad + h)
                        close()
                    }
                    drawPath(fill, Brush.verticalGradient(listOf(s.color.copy(alpha = 0.22f), Color.Transparent)))
                    drawPath(path, s.color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                points.forEach { drawCircle(s.color, radius = 3.dp.toPx(), center = it) }
            }
        }
    }
}
