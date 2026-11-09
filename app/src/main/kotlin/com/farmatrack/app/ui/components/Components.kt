package com.farmatrack.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Sanitizer
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.farmatrack.app.data.db.MedForm
import com.farmatrack.app.ui.theme.AppTheme

fun pillColor(colors: List<Color>, index: Int): Color = colors[Math.floorMod(index, colors.size)]

/** Ícono del medicamento: cápsula bicolor dibujada a mano o el símbolo de su presentación. */
@Composable
fun PillBadge(
    colorIndex: Int,
    form: MedForm,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val color = pillColor(AppTheme.status.pillColors, colorIndex)
    Box(
        modifier =
            modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.32f))
                .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        val icon = formIcon(form)
        if (icon == null) {
            CapsuleGlyph(color = color, modifier = Modifier.size(size * 0.62f))
        } else {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.52f))
        }
    }
}

private fun formIcon(form: MedForm): ImageVector? =
    when (form) {
        MedForm.TABLET, MedForm.CAPSULE, MedForm.OTHER -> null
        MedForm.DROPS -> Icons.Rounded.WaterDrop
        MedForm.SYRUP -> Icons.Rounded.LocalDrink
        MedForm.SACHET -> Icons.Rounded.Grain
        MedForm.INHALER -> Icons.Rounded.Air
        MedForm.INJECTION -> Icons.Rounded.Vaccines
        MedForm.CREAM -> Icons.Rounded.Sanitizer
    }

@Composable
fun CapsuleGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.rotate(-45f)) {
        val h = size.height * 0.42f
        val top = (size.height - h) / 2
        val radius = CornerRadius(h / 2, h / 2)
        val half = size.width / 2
        clipRect(right = half) {
            drawRoundRect(color = color, topLeft = Offset(0f, top), size = Size(size.width, h), cornerRadius = radius)
        }
        clipRect(left = half) {
            drawRoundRect(
                color = color.copy(alpha = 0.45f),
                topLeft = Offset(0f, top),
                size = Size(size.width, h),
                cornerRadius = radius,
            )
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.35f),
            topLeft = Offset(size.width * 0.16f, top + h * 0.2f),
            size = Size(size.width * 0.26f, h * 0.16f),
            cornerRadius = CornerRadius(h * 0.08f, h * 0.08f),
        )
    }
}

/** Barra de progreso redondeada con animación. */
@Composable
fun ProgressBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = color.copy(alpha = 0.18f),
    height: Dp = 10.dp,
) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), animationSpec = tween(600), label = "progress")
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(trackColor),
    ) {
        if (animated > 0f) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(animated)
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
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(20.dp))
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

/** Tarjeta de aviso con ícono, texto y una acción opcional. */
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
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(message, style = MaterialTheme.typography.bodySmall)
            }
            if (action != null) {
                Spacer(Modifier.width(8.dp))
                action()
            }
        }
    }
}
