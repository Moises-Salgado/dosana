package com.dosana.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.dosana.app.data.db.PillIcon

/** Imágenes de la pastilla para usar fuera de Compose (ícono grande de la notificación, widget). */
object PillArt {
    /** La pastilla sobre un círculo claro de su color, como la insignia de la app. */
    fun bitmap(context: Context, icon: PillIcon, color: Color, sizePx: Int = 192): Bitmap {
        val image = ImageBitmap(sizePx, sizePx)
        val side = sizePx.toFloat()
        CanvasDrawScope().draw(Density(context), LayoutDirection.Ltr, Canvas(image), Size(side, side)) {
            drawCircle(lerp(Color.White, color, 0.18f))
            val glyph = side * icon.glyphScale() * 1.08f
            inset((side - glyph) / 2) { drawPillGlyph(icon, color) }
        }
        return image.asAndroidBitmap()
    }
}
