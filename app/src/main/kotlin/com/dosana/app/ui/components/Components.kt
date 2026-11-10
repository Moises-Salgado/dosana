package com.dosana.app.ui.components

import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.State
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.PillIcon
import com.dosana.app.ui.theme.AppTheme

fun pillColor(colors: List<Color>, index: Int): Color = colors[Math.floorMod(index, colors.size)]

/** Insignia del medicamento: su ícono (o el de su presentación) sobre un fondo de su color. */
@Composable
fun PillBadge(
    colorIndex: Int,
    form: MedForm,
    icon: PillIcon = PillIcon.AUTO,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val color by animateColorAsState(pillColor(AppTheme.status.pillColors, colorIndex), label = "pillColor")
    Box(
        modifier =
            modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.32f))
                .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = icon.resolve(form), label = "pillIcon") { shown ->
            PillGlyphSized(shown, color, size)
        }
    }
}

/**
 * Texto de una sola línea que reduce un poco su tamaño cuando no cabe, en vez de partir
 * palabras. Pensado para etiquetas cortas en botones, selectores y estados.
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    minFontSize: TextUnit = 9.sp,
) {
    val resolvedColor = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val merged = style.merge(TextStyle(color = resolvedColor, fontWeight = fontWeight, textAlign = textAlign ?: TextAlign.Unspecified))
    val max = if (merged.fontSize.isSpecified) merged.fontSize else 14.sp
    val min = if (max.value < minFontSize.value) max else minFontSize
    BasicText(
        text = text,
        modifier = modifier,
        style = merged,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = min, maxFontSize = max, stepSize = 0.5.sp),
    )
}

/**
 * Selector de una opción entre pocas (2 a 4), con un indicador que se desliza.
 * Reemplaza a los botones segmentados, cuyas etiquetas se parten en pantallas angostas.
 */
@Composable
fun <T> ChoiceSegments(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector?)? = null,
    selectedColors: @Composable (T) -> Pair<Color, Color> = {
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    },
) {
    val index = options.indexOf(selected).coerceAtLeast(0)
    val position by animateFloatAsState(
        index.toFloat(),
        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "segment",
    )
    val (container, content) = selectedColors(selected)
    val indicator by animateColorAsState(container, label = "segmentColor")
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(4.dp)
                .drawBehind {
                    val w = size.width / options.size
                    drawRoundRect(
                        indicator,
                        topLeft = Offset(w * position, 0f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(size.height / 2),
                    )
                }
                .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val fg by animateColorAsState(
                if (isSelected) content else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "segmentText",
            )
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon?.invoke(option)?.let {
                    Icon(it, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                FitText(label(option), style = MaterialTheme.typography.labelLarge, color = fg)
            }
        }
    }
}

/** Barra de progreso redondeada que crece desde cero al aparecer y se anima al cambiar. */
@Composable
fun ProgressBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = color.copy(alpha = 0.18f),
    height: Dp = 10.dp,
) {
    val animated = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        animated.animateTo(fraction.coerceIn(0f, 1f), tween(durationMillis = 750, easing = FastOutSlowInEasing))
    }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(trackColor),
    ) {
        if (animated.value > 0f) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(animated.value)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(color),
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Surface(color = container, contentColor = content, shape = CircleShape, modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Encabezado grande de cada pestaña principal. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        actions()
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: String? = null,
    action: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 20.dp, end = if (action != null) 8.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        action?.invoke()
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyIllustration(icon)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

/**
 * Ilustración de los estados vacíos: dos manchas de color, el ícono al centro y tres pastillas
 * con destellos que flotan suave alrededor (quietas con "Quitar animaciones").
 */
@Composable
private fun EmptyIllustration(icon: ImageVector) {
    val reduce = AppTheme.reduceMotion
    val phase: State<Float> =
        if (reduce) {
            remember { mutableFloatStateOf(0.2f) }
        } else {
            rememberInfiniteTransition(label = "empty").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
                label = "emptyPhase",
            )
        }
    val scheme = MaterialTheme.colorScheme
    val pills = AppTheme.status.pillColors
    val sparkle = AppTheme.status.warning
    Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val a = (2 * Math.PI).toFloat() * phase.value
            val unit = size.minDimension
            drawCircle(scheme.tertiaryContainer, radius = unit * 0.30f, center = center + Offset(unit * 0.10f + kotlin.math.cos(a) * unit * 0.02f, -unit * 0.06f + kotlin.math.sin(a) * unit * 0.02f))
            drawCircle(scheme.primaryContainer, radius = unit * 0.33f, center = center + Offset(-unit * 0.05f, unit * 0.04f))
            val glyph = unit * 0.17f
            listOf(
                Triple(Offset(0.14f, 0.20f), PillIcon.CAPSULE, 0),
                Triple(Offset(0.84f, 0.26f), PillIcon.TABLET_ROUND, 1),
                Triple(Offset(0.80f, 0.82f), PillIcon.CAPLET, 3),
            ).forEachIndexed { i, (at, pill, color) ->
                val bob = kotlin.math.sin(a * (i + 1) + i * 2.1f) * unit * 0.025f
                val left = at.x * size.width - glyph / 2
                val top = at.y * size.height - glyph / 2 + bob
                inset(left, top, size.width - left - glyph, size.height - top - glyph) {
                    rotate(kotlin.math.sin(a + i) * 12f) { drawPillGlyph(pill, pills[color % pills.size]) }
                }
            }
            listOf(Offset(0.18f, 0.78f) to 0f, Offset(0.92f, 0.56f) to 2f, Offset(0.5f, 0.06f) to 4f).forEach { (at, shift) ->
                val pulse = 0.55f + 0.45f * kotlin.math.sin(a * 2 + shift)
                val r = unit * 0.035f * (0.7f + 0.3f * pulse)
                val c = Offset(at.x * size.width, at.y * size.height)
                val color = sparkle.copy(alpha = 0.4f + 0.5f * pulse)
                drawLine(color, c - Offset(r, 0f), c + Offset(r, 0f), strokeWidth = r * 0.45f, cap = StrokeCap.Round)
                drawLine(color, c - Offset(0f, r), c + Offset(0f, r), strokeWidth = r * 0.45f, cap = StrokeCap.Round)
            }
        }
        Icon(
            icon,
            contentDescription = null,
            tint = scheme.onPrimaryContainer,
            modifier =
                Modifier
                    .size(52.dp)
                    .graphicsLayer { translationY = kotlin.math.sin((2 * Math.PI).toFloat() * phase.value) * 3.dp.toPx() },
        )
    }
}

/**
 * Tarjeta de aviso con ícono, texto y una acción opcional. En pantallas angostas la acción
 * baja a su propia fila para que el texto use todo el ancho.
 */
@Composable
fun NoticeCard(
    icon: ImageVector,
    title: String,
    message: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints {
            val stacked = action != null && maxWidth < 440.dp
            val texts: @Composable RowScope.() -> Unit = {
                Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(message, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (stacked) {
                Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)) {
                    Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, content = texts)
                    Box(Modifier.align(Alignment.End)) { action?.invoke() }
                }
            } else {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    texts()
                    if (action != null) {
                        Spacer(Modifier.width(8.dp))
                        action()
                    }
                }
            }
        }
    }
}
