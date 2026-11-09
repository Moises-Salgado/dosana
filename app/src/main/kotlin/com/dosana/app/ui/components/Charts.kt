package com.dosana.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Una serie del gráfico: valores en orden cronológico (null = día sin dato). */
data class ChartSeries(val values: List<Float?>, val color: Color)

/**
 * Gráfico de líneas liviano que se dibuja de izquierda a derecha al aparecer.
 * [bands] marca rangos de referencia (p. ej. presión normal) como franjas suaves.
 * Con [tooltip], tocar o recorrer el gráfico con el dedo muestra el valor de cada punto.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    minValue: Float? = null,
    maxValue: Float? = null,
    bands: List<Pair<Float, Float>> = emptyList(),
    tooltip: ((index: Int) -> String?)? = null,
) {
    val all = series.flatMap { s -> s.values.filterNotNull() } + bands.flatMap { listOf(it.first, it.second) }
    if (all.isEmpty()) return
    val low = minValue ?: all.min()
    val high = (maxValue ?: all.max()).let { if (it - low < 1e-3f) low + 1f else it }
    val reveal = remember(series) { Animatable(0f) }
    LaunchedEffect(series) { reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val scheme = MaterialTheme.colorScheme
    val grid = scheme.outlineVariant.copy(alpha = 0.5f)
    val bandColor = scheme.primary.copy(alpha = 0.08f)
    val count = series.maxOf { it.values.size }
    val withData = (0 until count).filter { i -> series.any { it.values.getOrNull(i) != null } }

    var selected by remember(series) { mutableStateOf<Int?>(null) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(selected) { if (selected != null) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    val measurer = rememberTextMeasurer()
    val bubbleStyle = MaterialTheme.typography.labelMedium.copy(color = scheme.inverseOnSurface)
    val bubbleColor = scheme.inverseSurface
    val guide = scheme.onSurfaceVariant.copy(alpha = 0.45f)
    val ring = scheme.surface

    fun xOf(i: Int, width: Float) = if (count <= 1) width / 2 else i * width / (count - 1)

    fun nearest(x: Float, width: Float): Int? = withData.minByOrNull { abs(xOf(it, width) - x) }

    val gestures =
        if (tooltip == null) {
            Modifier
        } else {
            Modifier
                .pointerInput(series) {
                    detectTapGestures { offset ->
                        val i = nearest(offset.x, size.width.toFloat())
                        selected = if (i == selected) null else i
                    }
                }.pointerInput(series) {
                    detectHorizontalDragGestures(onDragStart = { selected = nearest(it.x, size.width.toFloat()) }) { change, _ ->
                        change.consume()
                        selected = nearest(change.position.x, size.width.toFloat())
                    }
                }
        }

    Canvas(modifier.fillMaxWidth().height(height).then(gestures)) {
        val pad = 6.dp.toPx()
        val w = size.width
        val h = size.height - pad * 2
        fun y(v: Float) = pad + h - (v - low) / (high - low) * h
        bands.forEach { (from, to) ->
            drawRect(bandColor, topLeft = Offset(0f, y(to)), size = Size(w, (y(from) - y(to)).coerceAtLeast(0f)))
        }
        listOf(0f, 0.5f, 1f).forEach { f ->
            val gy = pad + h * f
            drawLine(grid, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
        clipRect(right = w * reveal.value) {
            series.forEach { s ->
                val n = s.values.size
                if (n == 0) return@forEach
                val points = s.values.mapIndexedNotNull { i, v -> v?.let { Offset(xOf(i, w), y(it)) } }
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

        // Punto elegido: guía vertical, puntos resaltados y una burbuja con el valor.
        val index = selected ?: return@Canvas
        val text = tooltip?.invoke(index) ?: return@Canvas
        val x = xOf(index, w)
        drawLine(guide, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
        var top = size.height
        series.forEach { s ->
            val v = s.values.getOrNull(index) ?: return@forEach
            val center = Offset(x, y(v))
            top = minOf(top, center.y)
            drawCircle(ring, radius = 6.dp.toPx(), center = center)
            drawCircle(s.color, radius = 4.5.dp.toPx(), center = center)
        }
        val layout = measurer.measure(text, bubbleStyle)
        val padH = 8.dp.toPx()
        val padV = 4.dp.toPx()
        val bw = layout.size.width + padH * 2
        val bh = layout.size.height + padV * 2
        val left = (x - bw / 2).coerceIn(0f, (w - bw).coerceAtLeast(0f))
        // Sobre el punto más alto; si no cabe (gráficos bajos), debajo de él.
        val above = top - 10.dp.toPx() - bh
        val bubbleTop = if (above >= -pad * 2) above else (top + 10.dp.toPx()).coerceAtMost(size.height - bh)
        drawRoundRect(bubbleColor, topLeft = Offset(left, bubbleTop), size = Size(bw, bh), cornerRadius = CornerRadius(bh / 2, bh / 2))
        drawText(layout, topLeft = Offset(left + padH, bubbleTop + padV))
    }
}
