package com.dosana.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Sanitizer
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.PillIcon

/** Íconos que se ofrecen al editar un medicamento, en el orden en que se muestran. */
val selectablePillIcons: List<PillIcon> = PillIcon.entries.filter { it != PillIcon.AUTO }

/** Ícono efectivo: si es AUTO, el que corresponde a la presentación. */
fun PillIcon.resolve(form: MedForm): PillIcon =
    if (this != PillIcon.AUTO) {
        this
    } else {
        when (form) {
            MedForm.TABLET -> PillIcon.TABLET_ROUND
            MedForm.CAPSULE, MedForm.OTHER -> PillIcon.CAPSULE
            MedForm.DROPS -> PillIcon.DROPS
            MedForm.SYRUP -> PillIcon.SYRUP
            MedForm.SACHET -> PillIcon.SACHET
            MedForm.INHALER -> PillIcon.INHALER
            MedForm.INJECTION -> PillIcon.INJECTION
            MedForm.CREAM -> PillIcon.CREAM
        }
    }

internal fun PillIcon.vector(): ImageVector? =
    when (this) {
        PillIcon.DROPS -> Icons.Rounded.WaterDrop
        PillIcon.SYRUP -> Icons.Rounded.LocalDrink
        PillIcon.INHALER -> Icons.Rounded.Air
        PillIcon.INJECTION -> Icons.Rounded.Vaccines
        PillIcon.CREAM -> Icons.Rounded.Sanitizer
        PillIcon.SACHET -> Icons.Rounded.Grain
        PillIcon.PATCH -> Icons.Rounded.Healing
        PillIcon.HEART -> Icons.Rounded.Favorite
        PillIcon.BRAIN -> Icons.Rounded.Psychology
        PillIcon.SLEEP -> Icons.Rounded.Bedtime
        PillIcon.VITAMIN -> Icons.Rounded.Spa
        PillIcon.BLOOD -> Icons.Rounded.Bloodtype
        PillIcon.EYE -> Icons.Rounded.Visibility
        else -> null
    }

/**
 * Dibuja el ícono ya resuelto (ver [resolve]). Las formas de comprimido se dibujan a mano
 * para que se vean como pastillas reales; el resto usa íconos de Material.
 * [modifier] debe fijar el tamaño.
 */
@Composable
fun PillGlyph(icon: PillIcon, color: Color, modifier: Modifier = Modifier) {
    val vector = icon.vector()
    if (vector != null) {
        Icon(vector, contentDescription = null, tint = color, modifier = modifier)
        return
    }
    Canvas(modifier) { drawPillGlyph(icon, color) }
}

/**
 * Dibuja el ícono ya resuelto llenando el área actual. Sirve también fuera de Compose
 * (ícono grande de la notificación) a través de un CanvasDrawScope.
 */
fun DrawScope.drawPillGlyph(icon: PillIcon, color: Color) {
    icon.vector()?.let { vector ->
        drawImageVector(vector, color)
        return
    }
    when (icon) {
        PillIcon.TABLET_ROUND -> roundTablet(color, scored = false)
        PillIcon.TABLET_SCORED -> roundTablet(color, scored = true)
        PillIcon.TABLET_OVAL -> ovalTablet(color)
        PillIcon.CAPLET -> caplet(color)
        PillIcon.SOFTGEL -> softgel(color)
        else -> capsule(color)
    }
}

/** Dibuja un ícono de Material (sus trazados) escalado al área actual, en un solo color. */
private fun DrawScope.drawImageVector(vector: ImageVector, color: Color) {
    scale(size.width / vector.viewportWidth, size.height / vector.viewportHeight, pivot = Offset.Zero) {
        fun walk(group: androidx.compose.ui.graphics.vector.VectorGroup) {
            group.forEach { node ->
                when (node) {
                    is androidx.compose.ui.graphics.vector.VectorPath -> {
                        val path = androidx.compose.ui.graphics.vector.PathParser().addPathNodes(node.pathData).toPath()
                        path.fillType = node.pathFillType
                        drawPath(path, color)
                    }
                    is androidx.compose.ui.graphics.vector.VectorGroup -> walk(node)
                }
            }
        }
        walk(vector.root)
    }
}

private val Shine = Color.White.copy(alpha = 0.45f)

private fun DrawScope.roundTablet(color: Color, scored: Boolean) {
    val r = size.minDimension * 0.42f
    drawCircle(color, radius = r, center = center)
    // Bisel: anillo interior más claro.
    drawCircle(Color.White.copy(alpha = 0.22f), radius = r * 0.76f, center = center, style = Stroke(width = r * 0.1f))
    if (scored) {
        rotate(-30f) {
            drawLine(
                Color.White.copy(alpha = 0.6f),
                start = Offset(center.x - r * 0.62f, center.y),
                end = Offset(center.x + r * 0.62f, center.y),
                strokeWidth = r * 0.14f,
                cap = StrokeCap.Round,
            )
        }
    }
    drawCircle(Shine, radius = r * 0.16f, center = Offset(center.x - r * 0.42f, center.y - r * 0.42f))
}

private fun DrawScope.ovalTablet(color: Color) {
    rotate(-35f) {
        val w = size.width * 0.9f
        val h = size.height * 0.56f
        val topLeft = Offset((size.width - w) / 2, (size.height - h) / 2)
        drawOval(color, topLeft = topLeft, size = Size(w, h))
        drawOval(
            Color.White.copy(alpha = 0.22f),
            topLeft = topLeft + Offset(w * 0.12f, h * 0.14f),
            size = Size(w * 0.76f, h * 0.72f),
            style = Stroke(width = h * 0.07f),
        )
        drawOval(Shine, topLeft = topLeft + Offset(w * 0.16f, h * 0.2f), size = Size(w * 0.22f, h * 0.16f))
    }
}

private fun DrawScope.caplet(color: Color) {
    rotate(-45f) {
        val w = size.width * 0.92f
        val h = size.height * 0.4f
        val topLeft = Offset((size.width - w) / 2, (size.height - h) / 2)
        drawRoundRect(color, topLeft = topLeft, size = Size(w, h), cornerRadius = CornerRadius(h * 0.42f))
        drawLine(
            Color.White.copy(alpha = 0.55f),
            start = Offset(center.x, topLeft.y + h * 0.22f),
            end = Offset(center.x, topLeft.y + h * 0.78f),
            strokeWidth = h * 0.12f,
            cap = StrokeCap.Round,
        )
        drawRoundRect(
            Shine,
            topLeft = topLeft + Offset(w * 0.1f, h * 0.2f),
            size = Size(w * 0.26f, h * 0.16f),
            cornerRadius = CornerRadius(h * 0.08f),
        )
    }
}

private fun DrawScope.softgel(color: Color) {
    rotate(-35f) {
        val w = size.width * 0.84f
        val h = size.height * 0.6f
        val topLeft = Offset((size.width - w) / 2, (size.height - h) / 2)
        drawOval(color.copy(alpha = 0.8f), topLeft = topLeft, size = Size(w, h))
        drawOval(color, topLeft = topLeft, size = Size(w, h), style = Stroke(width = h * 0.08f))
        drawOval(Color.White.copy(alpha = 0.6f), topLeft = topLeft + Offset(w * 0.18f, h * 0.18f), size = Size(w * 0.34f, h * 0.24f))
    }
}

/** Cápsula bicolor (la forma clásica de la marca). */
private fun DrawScope.capsule(color: Color) {
    rotate(-45f) {
        val h = size.height * 0.42f
        val top = (size.height - h) / 2
        val radius = CornerRadius(h / 2, h / 2)
        val half = size.width / 2
        clipRect(right = half) {
            drawRoundRect(color = color, topLeft = Offset(0f, top), size = Size(size.width, h), cornerRadius = radius)
        }
        clipRect(left = half) {
            drawRoundRect(color = color.copy(alpha = 0.45f), topLeft = Offset(0f, top), size = Size(size.width, h), cornerRadius = radius)
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.35f),
            topLeft = Offset(size.width * 0.16f, top + h * 0.2f),
            size = Size(size.width * 0.26f, h * 0.16f),
            cornerRadius = CornerRadius(h * 0.08f, h * 0.08f),
        )
    }
}

/** true para las formas de comprimido dibujadas a mano (llenan más espacio que los íconos). */
fun PillIcon.isDrawnShape(): Boolean = vector() == null

/** Tamaño relativo del glifo dentro de la insignia. */
internal fun PillIcon.glyphScale(): Float = if (isDrawnShape()) 0.66f else 0.54f

@Composable
internal fun PillGlyphSized(icon: PillIcon, color: Color, badge: androidx.compose.ui.unit.Dp) {
    PillGlyph(icon, color, Modifier.size(badge * icon.glyphScale()))
}
