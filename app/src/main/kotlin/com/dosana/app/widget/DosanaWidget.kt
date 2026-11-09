package com.dosana.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.dosana.app.DosanaApp
import com.dosana.app.MainActivity
import com.dosana.app.R
import com.dosana.app.domain.Adherence
import com.dosana.app.domain.Dates
import com.dosana.app.domain.DoseItem
import com.dosana.app.domain.DoseKey
import com.dosana.app.domain.DoseState
import com.dosana.app.domain.Schedule
import com.dosana.app.domain.displayName
import java.time.LocalDate
import java.time.LocalDateTime

private data class WidgetState(val taken: Int, val expected: Int, val open: List<DoseItem>)

private val MED = ActionParameters.Key<Long>("med")
private val DAY = ActionParameters.Key<Long>("day")
private val MINUTE = ActionParameters.Key<Int>("minute")

/** Widget "Próxima toma": progreso del día y las siguientes tomas con un botón para registrarlas. */
class DosanaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = load(context)
        provideContent { GlanceTheme { Content(context, state) } }
    }

    private suspend fun load(context: Context): WidgetState {
        val container = (context.applicationContext as DosanaApp).container
        val clock = container.clock()
        val now = LocalDateTime.now(clock)
        val today: LocalDate = now.toLocalDate()
        val profile = container.settings.current().activeProfileId
        val meds = container.db.medicationDao().getActiveForProfile(profile)
        val logs = container.db.doseLogDao().getRange(today, today)
        val items = Schedule.itemsOn(meds, logs, today, now)
        val stats = Adherence.forDay(meds.filter { !Schedule.isAsNeeded(it) }, logs, today)
        return WidgetState(stats.taken, stats.expected, items.filter { it.state == DoseState.PENDING || it.state == DoseState.LATE }.take(3))
    }

    @Composable
    private fun Content(context: Context, state: WidgetState) {
        Column(
            GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface).cornerRadius(20.dp).padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Text(
                context.getString(R.string.widget_name),
                style = TextStyle(color = GlanceTheme.colors.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp),
            )
            Text(
                when {
                    state.expected == 0 -> context.getString(R.string.widget_no_doses)
                    state.open.isEmpty() && state.taken == state.expected -> context.getString(R.string.widget_all_done)
                    else -> context.getString(R.string.widget_progress, state.taken, state.expected)
                },
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            )
            Spacer(GlanceModifier.height(8.dp))
            state.open.forEach { item ->
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(GlanceModifier.defaultWeight()) {
                        Text(
                            "${Dates.time(item.dose.time)} · ${item.dose.medication.displayName()}",
                            style = TextStyle(
                                color = if (item.state == DoseState.LATE) GlanceTheme.colors.error else GlanceTheme.colors.onSurface,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    androidx.glance.Button(
                        text = context.getString(R.string.widget_take),
                        onClick =
                            actionRunCallback<TakeDoseAction>(
                                actionParametersOf(
                                    MED to item.dose.medication.id,
                                    DAY to item.dose.date.toEpochDay(),
                                    MINUTE to item.dose.minuteOfDay,
                                ),
                            ),
                    )
                }
            }
        }
    }

    companion object {
        suspend fun refresh(context: Context) {
            runCatching { DosanaWidget().updateAll(context) }
        }
    }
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
