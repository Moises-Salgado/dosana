package com.farmatrack.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.farmatrack.app.FarmaTrackApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

private val Context.container get() = (applicationContext as FarmaTrackApp).container

/** Se dispara a la hora de una toma (o al terminar un "posponer"). */
class DoseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        runAsync {
            when (intent.action) {
                ACTION_DUE -> {
                    val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT, 0L)
                    val from = if (triggerAt > 0) Instant.ofEpochMilli(triggerAt) else Instant.now().minusSeconds(60)
                    container.reminders.dueDoses(from).forEach(container.notifier::showDose)
                    val after = LocalDateTime.ofInstant(maxOf(from, Instant.now()), ZoneId.systemDefault())
                    container.reminders.reconcile(after)
                }
                ACTION_SNOOZED -> {
                    val key = intent.doseKey() ?: return@runAsync
                    val alreadyLogged = container.db.doseLogDao().find(key.medicationId, key.date, key.minuteOfDay) != null
                    val med = container.db.medicationDao().getById(key.medicationId)
                    if (!alreadyLogged && med != null && med.active) {
                        val time = java.time.LocalTime.of(key.minuteOfDay / 60, key.minuteOfDay % 60)
                        container.notifier.showDose(com.farmatrack.app.domain.PlannedDose(med, key.date, time))
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_DUE = "com.farmatrack.app.action.DOSE_DUE"
        const val ACTION_SNOOZED = "com.farmatrack.app.action.DOSE_SNOOZED"
        const val EXTRA_TRIGGER_AT = "triggerAt"
    }
}

/** Botones de la notificación: Tomada, Posponer y Omitir. */
class DoseActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.doseKey() ?: return
        val container = context.container
        runAsync {
            when (intent.action) {
                ACTION_TAKE -> container.treatment.take(key)
                ACTION_SKIP -> container.treatment.skip(key)
                ACTION_SNOOZE -> {
                    container.notifier.cancelDose(key)
                    container.reminders.snooze(key)
                }
            }
        }
    }

    companion object {
        const val ACTION_TAKE = "com.farmatrack.app.action.TAKE"
        const val ACTION_SKIP = "com.farmatrack.app.action.SKIP"
        const val ACTION_SNOOZE = "com.farmatrack.app.action.SNOOZE"
    }
}

/** Reprograma la próxima alarma tras reiniciar, cambiar la hora o actualizar la app. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        runAsync { container.reminders.reconcile() }
    }
}
