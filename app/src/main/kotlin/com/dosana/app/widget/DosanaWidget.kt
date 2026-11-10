package com.dosana.app.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.dosana.app.DosanaApp
import com.dosana.app.MainActivity
import com.dosana.app.R
import com.dosana.app.domain.Dates
import com.dosana.app.domain.DoseItem
import com.dosana.app.domain.DoseKey
import com.dosana.app.domain.DoseState
import com.dosana.app.domain.Schedule
import com.dosana.app.domain.displayName
import com.dosana.app.ui.components.PillArt
import com.dosana.app.ui.components.resolve
import com.dosana.app.ui.theme.pillColorOf
import com.materialkolor.hct.Hct
import java.time.LocalDate
import java.time.LocalDateTime

/** Lo que muestra el widget: avance del día y las tomas por registrar (atrasadas primero). */
private data class WidgetState(val taken: Int, val total: Int, val open: List<DoseItem>) {
    val fraction: Float get() = if (total == 0) 0f else taken.toFloat() / total
    val allDone: Boolean get() = total > 0 && taken == total
}

private val MED = ActionParameters.Key<Long>("med")
private val DAY = ActionParameters.Key<Long>("day")
private val MINUTE = ActionParameters.Key<Int>("minute")

private val SMALL = DpSize(110.dp, 110.dp)
private val WIDE = DpSize(240.dp, 110.dp)
private val MEDIUM = DpSize(240.dp, 150.dp)
private val TALL = DpSize(240.dp, 200.dp)
private val TALLER = DpSize(240.dp, 260.dp)

/**
 * Widget de Dosana en tres tamaños: chico (anillo del día y la próxima hora), ancho (anillo y la
 * próxima toma con botón) y alto (anillo y hasta tres tomas con el ícono de cada pastilla).
 */
class DosanaWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, MEDIUM, TALL, TALLER))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = load(context)
        provideContent { GlanceTheme { Content(context, state) } }
    }

    private suspend fun load(context: Context): WidgetState {
        val container = (context.applicationContext as DosanaApp).container
        val now = LocalDateTime.now(container.clock())
        val today: LocalDate = now.toLocalDate()
        val profile = container.settings.current().activeProfileId
        val meds = container.db.medicationDao().getActiveForProfile(profile)
        val logs = container.db.doseLogDao().getRange(today, today)
        val items = Schedule.itemsOn(meds, logs, today, now)
        val open = items.filter { it.state == DoseState.LATE } + items.filter { it.state == DoseState.PENDING }
        return WidgetState(items.count { it.state == DoseState.TAKEN }, items.size, open.take(3))
    }

    @Composable
    private fun Content(context: Context, state: WidgetState) {
        val size = LocalSize.current
        Box(
            GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface).cornerRadius(24.dp).padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            // LocalSize es el tamaño declarado que se eligió (no el real).
            when {
                size.width < WIDE.width -> Small(context, state)
                size.height < MEDIUM.height -> Wide(context, state)
                else -> Tall(context, state, rows = if (size.height >= TALLER.height) 3 else if (size.height >= TALL.height) 2 else 1)
            }
        }
    }

    @Composable
    private fun Small(context: Context, state: WidgetState) {
        Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            Ring(context, state, 64)
            Spacer(GlanceModifier.height(6.dp))
            Text(
                state.open.firstOrNull()?.let { Dates.time(it.dose.time) } ?: context.getString(if (state.allDone) R.string.widget_done_short else R.string.widget_no_doses),
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                maxLines = 1,
            )
        }
    }

    /** Ancho y bajo (una fila de celdas): anillo y la próxima toma en una línea; tocar abre la app. */
    @Composable
    private fun Wide(context: Context, state: WidgetState) {
        val next = state.open.firstOrNull()
        Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Ring(context, state, 56)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Header(context, state)
                if (next != null) {
                    Text(
                        "${Dates.time(next.dose.time)} · ${next.dose.medication.displayName()}",
                        style = TextStyle(
                            color = if (next.state == DoseState.LATE) GlanceTheme.colors.error else GlanceTheme.colors.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }

    /** Más alto: anillo arriba y debajo las tomas por registrar, cada una con su botón. */
    @Composable
    private fun Tall(context: Context, state: WidgetState, rows: Int) {
        Column(GlanceModifier.fillMaxSize()) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Ring(context, state, 52)
                Spacer(GlanceModifier.width(12.dp))
                Column(GlanceModifier.defaultWeight()) { Header(context, state) }
            }
            Spacer(GlanceModifier.height(6.dp))
            state.open.take(rows).forEach { item ->
                DoseRow(context, item)
                Spacer(GlanceModifier.height(4.dp))
            }
        }
    }

    @Composable
    private fun Header(context: Context, state: WidgetState) {
        Text(context.getString(R.string.widget_name), style = TextStyle(color = GlanceTheme.colors.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp), maxLines = 1)
        Text(
            when {
                state.total == 0 -> context.getString(R.string.widget_no_doses)
                state.allDone -> context.getString(R.string.widget_all_done)
                else -> context.getString(R.string.widget_progress, state.taken, state.total)
            },
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            maxLines = 1,
        )
    }

    /** Anillo con la parte del día tomada y "1/2" al centro. */
    @Composable
    private fun Ring(context: Context, state: WidgetState, sizeDp: Int) {
        Box(GlanceModifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
            Image(ImageProvider(ringBitmap(context, state.fraction)), contentDescription = null, modifier = GlanceModifier.size(sizeDp.dp))
            Text(
                if (state.total == 0) "—" else "${state.taken}/${state.total}",
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = if (sizeDp >= 70) 16.sp else 14.sp),
                maxLines = 1,
            )
        }
    }

    @Composable
    private fun DoseRow(context: Context, item: DoseItem) {
        val med = item.dose.medication
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(
                ImageProvider(PillArt.bitmap(context, med.icon.resolve(med.form), pillColorOf(med.colorIndex, isDark(context)), 96)),
                contentDescription = null,
                modifier = GlanceModifier.size(26.dp),
            )
            Spacer(GlanceModifier.width(8.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    Dates.time(item.dose.time),
                    style = TextStyle(
                        color = if (item.state == DoseState.LATE) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    ),
                    maxLines = 1,
                )
                Text(med.displayName(), style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Medium, fontSize = 13.sp), maxLines = 1)
            }
            Spacer(GlanceModifier.width(6.dp))
            TakeButton(context, item)
        }
    }

    @Composable
    private fun TakeButton(context: Context, item: DoseItem) {
        androidx.glance.Button(
            text = context.getString(R.string.widget_take),
            onClick = actionRunCallback<TakeDoseAction>(actionParametersOf(MED to item.dose.medication.id, DAY to item.dose.date.toEpochDay(), MINUTE to item.dose.minuteOfDay)),
        )
    }

    companion object {
        suspend fun refresh(context: Context) {
            runCatching { DosanaWidget().updateAll(context) }
        }
    }
}

private fun isDark(context: Context): Boolean =
    context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

/** Dibuja el anillo: pista tenue y avance con el mismo color de estado que la tarjeta de Hoy (ámbar → verde). */
private fun ringBitmap(context: Context, fraction: Float, sizePx: Int = 192): Bitmap {
    val dark = isDark(context)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val stroke = sizePx * 0.12f
    val rect = RectF(stroke / 2, stroke / 2, sizePx - stroke / 2, sizePx - stroke / 2)
    val track =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = if (dark) 0x33FFFFFF else 0x1F000000
        }
    canvas.drawArc(rect, 0f, 360f, false, track)
    if (fraction > 0f) {
        val progress =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = Hct.from(72.0 + 74.0 * fraction, 56.0, if (dark) 72.0 else 48.0).toInt()
            }
        canvas.drawArc(rect, -90f, 360f * fraction.coerceAtMost(1f), false, progress)
    }
    return bitmap
}

class DosanaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DosanaWidget()
}

/** Botón "Tomar" del widget: registra la toma (descuenta stock y reprograma avisos). */
class TakeDoseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val med = parameters[MED] ?: return
        val day = parameters[DAY] ?: return
        val minute = parameters[MINUTE] ?: return
        val container = (context.applicationContext as DosanaApp).container
        container.treatment.take(DoseKey(med, LocalDate.ofEpochDay(day), minute))
        DosanaWidget().update(context, glanceId)
    }
}
