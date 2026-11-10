package com.dosana.app.ui.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessAlarm
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dosana.app.R
import com.dosana.app.domain.Dates
import com.dosana.app.domain.DoseItem
import com.dosana.app.domain.DoseState
import com.dosana.app.domain.displayName
import com.dosana.app.ui.components.ConfettiBurst
import com.dosana.app.ui.theme.AppTheme
import com.dosana.app.ui.theme.PercentStyle
import com.materialkolor.hct.Hct
import java.time.Duration
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tarjeta principal de Hoy. El fondo es una "aurora" de manchas de color que se desplazan lento;
 * una ola sube con la parte del día ya tomada y el color de estado pasa de ámbar a verde.
 * Con "Quitar animaciones" el fondo queda quieto.
 */
@Composable
internal fun AdherenceCard(
    state: TodayUiState,
    onTake: (List<DoseItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stats = state.stats
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = AppTheme.reduceMotion
    // En oscuro se usan los tonos "container": la tarjeta no encandila y el texto claro se lee bien.
    val dark = scheme.surface.luminance() < 0.5f
    val base = if (dark) scheme.primaryContainer else scheme.primary
    val accent = if (dark) scheme.tertiaryContainer else scheme.tertiary
    val onColor = if (dark) scheme.onPrimaryContainer else scheme.onPrimary
    val glow = lerp(base, onColor, if (dark) 0.10f else 0.22f)
    val waveColor = onColor.copy(alpha = if (dark) 0.07f else 0.12f)

    val items = state.sections.flatMap { it.second }
    val total = items.size
    val takenCount = items.count { it.state == DoseState.TAKEN }
    val dayProgress = if (total == 0) 0f else takenCount.toFloat() / total
    val complete = total > 0 && takenCount == total

    // Celebra solo cuando el día se completa mientras miras la app, no al abrirla.
    var celebrations by rememberSaveable { mutableIntStateOf(0) }
    var wasComplete by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(complete, total, state.date) {
        if (total == 0 || !state.isToday) {
            wasComplete = null
            return@LaunchedEffect
        }
        if (wasComplete == false && complete) celebrations++
        wasComplete = complete
    }

    // El nivel de la ola y el número suben desde cero al abrir: la ola "se llena" con un leve vaivén.
    val level = remember { Animatable(0f) }
    LaunchedEffect(dayProgress) { level.animateTo(dayProgress, spring(dampingRatio = 0.55f, stiffness = 38f)) }
    val percentTarget = stats.percent ?: 0
    val percent = remember { Animatable(0f) }
    LaunchedEffect(percentTarget) { percent.animateTo(percentTarget.toFloat(), tween(durationMillis = 900, easing = FastOutSlowInEasing)) }

    val phase: State<Float> =
        if (reduceMotion) {
            remember { mutableFloatStateOf(0.12f) }
        } else {
            rememberInfiniteTransition(label = "aurora").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMillis = 22_000, easing = LinearEasing)),
                label = "auroraPhase",
            )
        }
    // Brillo que cruza la tarjeta al completar el día.
    val shine = remember { Animatable(0f) }
    LaunchedEffect(celebrations) {
        if (celebrations > 0 && !reduceMotion) {
            shine.snapTo(0f)
            shine.animateTo(1f, tween(durationMillis = 1300, easing = FastOutSlowInEasing))
            shine.snapTo(0f)
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .drawWithCache {
                    val front = Path()
                    val back = Path()
                    onDrawBehind {
                        val progress = level.value.coerceIn(0f, 1f)
                        drawAurora(phase.value, base, accent, glow, progressColor(progress, dark), progress)
                        drawWave(progress, phase.value, waveColor, front, back)
                        val s = shine.value
                        if (s > 0f && s < 1f) drawShine(s, onColor)
                    }
                },
    ) {
        Column(Modifier.padding(20.dp).animateContentSize()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(if (state.isToday) R.string.adherence_today else R.string.adherence_day),
                    style = MaterialTheme.typography.titleSmall,
                    color = onColor.copy(alpha = 0.92f),
                )
                if (state.isToday && state.streak >= 2) StreakChip(state.streak, onColor)
            }
            Spacer(Modifier.height(2.dp))
            HeadlineNumbers(state, total, takenCount, percent.value.roundToInt(), onColor)
            Spacer(Modifier.height(12.dp))
            DayBar(level.value, onColor)
            Spacer(Modifier.height(14.dp))
            NextDoseRow(state, items, complete, onColor, base, onTake)
        }
        ConfettiBurst(trigger = celebrations, modifier = Modifier.matchParentSize())
    }
}

@Composable
private fun HeadlineNumbers(state: TodayUiState, total: Int, takenCount: Int, percent: Int, onColor: Color) {
    val stats = state.stats
    Row(verticalAlignment = Alignment.Bottom) {
        val (big, small) =
            when {
                stats.expected > 0 -> "$percent %" to pluralStringResource(R.plurals.adherence_doses, total, takenCount, total)
                // Aún no vence ninguna toma: en vez de un guion, cuántas quedan por tomar.
                !state.isPast -> "$total" to stringResource(if (state.isToday) R.string.adherence_to_take_today else R.string.adherence_to_take_day)
                else -> "—" to ""
            }
        Text(big, style = PercentStyle, color = onColor, maxLines = 1, softWrap = false)
        if (small.isNotEmpty()) {
            Spacer(Modifier.width(12.dp))
            Text(small, style = MaterialTheme.typography.bodyLarge, color = onColor.copy(alpha = 0.92f), modifier = Modifier.padding(bottom = 9.dp))
        }
    }
}

/** Barra de la parte del día ya tomada; sigue el mismo nivel animado que la ola. */
@Composable
private fun DayBar(fraction: Float, onColor: Color) {
    val track = onColor.copy(alpha = 0.22f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .drawWithCache {
                onDrawBehind {
                    drawRect(track)
                    val f = fraction.coerceIn(0f, 1f)
                    if (f > 0f) {
                        val r = size.height / 2
                        drawRoundRect(onColor, size = size.copy(width = max(size.height, size.width * f)), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
                    }
                }
            },
    )
}

@Composable
private fun StreakChip(days: Int, onColor: Color) {
    Surface(color = onColor.copy(alpha = 0.16f), contentColor = onColor, shape = CircleShape) {
        Row(Modifier.padding(start = 8.dp, end = 10.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(pluralStringResource(R.plurals.today_streak, days, days), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
        }
    }
}

/** Mensaje de la próxima toma (o de las atrasadas) con cuenta regresiva y el botón "Tomar". */
@Composable
private fun NextDoseRow(
    state: TodayUiState,
    items: List<DoseItem>,
    complete: Boolean,
    onColor: Color,
    base: Color,
    onTake: (List<DoseItem>) -> Unit,
) {
    val late = if (state.isToday) items.filter { it.state == DoseState.LATE } else emptyList()
    val next = state.next
    // Tomas de la misma hora que la próxima (p. ej. dos medicamentos a las 08:00).
    val nextGroup = if (next == null) emptyList() else items.filter { it.state == DoseState.PENDING && it.dose.dateTime == next.dose.dateTime }
    val nextSoon = next != null && !next.dose.dateTime.isAfter(state.now.plusMinutes(TAKE_ALL_WINDOW_MINUTES))
    val ctaItems =
        when {
            late.isNotEmpty() -> late
            nextSoon -> nextGroup
            else -> emptyList()
        }
    val missing = state.stats.expected - state.stats.taken - state.stats.skipped
    val names = nextGroup.joinToString(", ") { it.dose.medication.displayName() }
    val message =
        when {
            state.date.isAfter(state.today) -> stringResource(R.string.msg_future)
            state.isPast && missing > 0 -> pluralStringResource(R.plurals.msg_past_missing, missing, missing)
            state.isPast -> stringResource(R.string.msg_past_complete)
            complete -> stringArrayResource(R.array.msg_complete_variants).let { it[Math.floorMod(state.date.toEpochDay(), it.size.toLong()).toInt()] }
            late.size == 1 -> stringResource(R.string.msg_late_one, late.first().dose.medication.displayName(), Dates.time(late.first().dose.time))
            late.isNotEmpty() || items.any { it.state == DoseState.MISSED } -> stringResource(R.string.msg_late)
            next != null -> stringResource(R.string.msg_next, names, Dates.time(next.dose.time))
            items.isNotEmpty() -> stringResource(R.string.msg_past_complete)
            else -> stringResource(R.string.msg_rest)
        }
    val countdown = if (state.isToday && late.isEmpty() && next != null && !complete) countdownText(Duration.between(state.now, next.dose.dateTime).toMinutes()) else null
    val icon =
        when {
            complete -> Icons.Rounded.Celebration
            late.isNotEmpty() -> Icons.Rounded.AccessAlarm
            else -> Icons.Rounded.Schedule
        }

    val texts: @Composable (Modifier) -> Unit = { mod ->
        AnimatedContent(
            targetState = Triple(message, countdown, icon),
            transitionSpec = { (fadeIn(tween(300)) + slideInVertically { it / 2 }) togetherWith fadeOut(tween(150)) },
            modifier = mod,
            label = "nextMessage",
        ) { (text, left, ic) ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(ic, contentDescription = null, tint = onColor, modifier = Modifier.padding(top = 1.dp).size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = onColor, fontWeight = FontWeight.Medium)
                    if (left != null) Text(left, style = MaterialTheme.typography.labelMedium, color = onColor.copy(alpha = 0.8f))
                }
            }
        }
    }
    val button: @Composable () -> Unit = {
        Button(
            onClick = { onTake(ctaItems) },
            colors = ButtonDefaults.buttonColors(containerColor = onColor, contentColor = base),
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
            Text(stringResource(if (ctaItems.size > 1) R.string.take_all else R.string.take), maxLines = 1)
        }
    }

    if (ctaItems.isEmpty()) {
        texts(Modifier)
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth / LocalDensity.current.fontScale < 300.dp
        if (stacked) {
            Column {
                texts(Modifier)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.align(Alignment.End)) { button() }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                texts(Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                button()
            }
        }
    }
}

@Composable
private fun countdownText(minutes: Long): String =
    when {
        minutes <= 0 -> stringResource(R.string.countdown_now)
        minutes < 60 -> stringResource(R.string.countdown_minutes, minutes.toInt())
        minutes % 60 == 0L -> stringResource(R.string.countdown_hours, (minutes / 60).toInt())
        else -> stringResource(R.string.countdown_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toInt())
    }

/**
 * Color de estado: ámbar al empezar el día y verde al completarlo. Se recorre el tono (hue) en HCT
 * con luminosidad fija, así el texto mantiene el mismo contraste en todo el trayecto.
 */
private fun progressColor(progress: Float, dark: Boolean): Color {
    val hue = 72.0 + (146.0 - 72.0) * progress
    return Color(Hct.from(hue, if (dark) 42.0 else 52.0, if (dark) 32.0 else 42.0).toInt())
}

private const val TAU = (2 * PI).toFloat()

/** Fondo de color con tres manchas que se desplazan en órbitas suaves (ciclo continuo, sin saltos). */
private fun DrawScope.drawAurora(t: Float, base: Color, accent: Color, glow: Color, status: Color, progress: Float) {
    drawRect(base)
    val w = size.width
    val h = size.height
    val r = max(w, h)
    val a = TAU * t
    fun blob(color: Color, center: Offset, radius: Float, alpha: Float) {
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), center = center, radius = radius),
            radius = radius,
            center = center,
        )
    }
    blob(accent, Offset(w * (0.82f + 0.14f * cos(a)), h * (0.12f + 0.28f * sin(a))), r * 0.72f, 0.85f)
    blob(glow, Offset(w * (0.28f + 0.22f * sin(a + 1.3f)), h * (0.05f + 0.22f * cos(2 * a))), r * 0.55f, 0.55f)
    // La mancha de estado crece con el avance del día: al completarlo, el verde domina.
    blob(status, Offset(w * (0.18f + 0.22f * cos(a + 2.6f)), h * (0.98f + 0.14f * sin(a + 0.7f))), r * (0.5f + 0.6f * progress), 0.6f + 0.3f * progress)
}

/** Dos olas superpuestas cuyo nivel es la parte del día tomada; se aquietan cerca de 0 y de 100 %. */
private fun DrawScope.drawWave(level: Float, t: Float, color: Color, front: Path, back: Path) {
    if (level <= 0.002f) return
    val w = size.width
    val h = size.height
    val baseY = h * (1f - level)
    val calm = (min(level, 1f - level) * 6f).coerceIn(0f, 1f)
    val step = 10.dp.toPx()
    fun wave(path: Path, amplitude: Float, length: Float, shift: Float) {
        path.reset()
        path.moveTo(0f, h)
        var x = 0f
        while (x < w) {
            path.lineTo(x, baseY + amplitude * calm * sin(TAU * x / length + shift))
            x += step
        }
        path.lineTo(w, baseY + amplitude * calm * sin(TAU * w / length + shift))
        path.lineTo(w, h)
        path.close()
    }
    wave(back, 5.dp.toPx(), w * 0.62f, -TAU * 2 * t)
    drawPath(back, color.copy(alpha = color.alpha * 0.7f))
    wave(front, 7.dp.toPx(), w * 0.95f, TAU * t)
    drawPath(front, color)
}

/** Franja de luz diagonal que cruza la tarjeta una vez. */
private fun DrawScope.drawShine(progress: Float, light: Color) {
    val w = size.width
    val x = -w * 0.4f + progress * w * 1.8f
    val band = w * 0.28f
    drawRect(
        Brush.linearGradient(
            listOf(Color.Transparent, light.copy(alpha = 0.32f), Color.Transparent),
            start = Offset(x - band, 0f),
            end = Offset(x + band, size.height),
        ),
    )
}
