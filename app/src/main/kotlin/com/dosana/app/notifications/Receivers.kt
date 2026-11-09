package com.dosana.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dosana.app.DosanaApp
import com.dosana.app.domain.PlannedDose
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

private val Context.container get() = (applicationContext as DosanaApp).container

/** Se dispara a la hora de una toma o de un re-aviso, al terminar un "posponer" y en la prueba de alarma. */
class DoseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        runAsync {
            when (intent.action) {
                ACTION_DUE -> {
                    val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT, 0L)
                    val from = if (triggerAt > 0) Instant.ofEpochMilli(triggerAt) else Instant.now().minusSeconds(60)
                    val profiles = container.db.profileDao().getAll()
                    val names = if (profiles.size > 1) profiles.associate { it.id to it.name } else emptyMap()
                    container.reminders.dueAlerts(from).forEach { (dose, repeat) ->
                        container.notifier.showDose(dose, repeat, names[dose.medication.profileId])
                    }
                    val after = LocalDateTime.ofInstant(maxOf(from, Instant.now()), ZoneId.systemDefault())
                    container.reminders.reconcile(after)
                }
                ACTION_SNOOZED -> {
                    val key = intent.doseKey() ?: return@runAsync
                    val alreadyLogged = container.db.doseLogDao().find(key.medicationId, key.date, key.minuteOfDay) != null
                    val med = container.db.medicationDao().getById(key.medicationId)
                    if (!alreadyLogged && med != null && med.active) {
                        container.notifier.showDose(PlannedDose(med, key.date, key.time), repeat = 1)
                    }
                }
                ACTION_TEST -> container.notifier.showAlarmTest()
            }
        }
    }

    companion object {
        const val ACTION_DUE = "com.dosana.app.action.DOSE_DUE"
        const val ACTION_SNOOZED = "com.dosana.app.action.DOSE_SNOOZED"
        const val ACTION_TEST = "com.dosana.app.action.ALARM_TEST"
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
        const val ACTION_TAKE = "com.dosana.app.action.TAKE"
        const val ACTION_SKIP = "com.dosana.app.action.SKIP"
        const val ACTION_SNOOZE = "com.dosana.app.action.SNOOZE"
    }
}

/** Seguimiento de síntomas: pregunta "¿sigue?" y atiende sus respuestas. */
class SymptomFollowUpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        val effectId = intent.getLongExtra(EXTRA_EFFECT, -1L)
        runAsync {
            when (intent.action) {
                ACTION_DUE -> {
                    container.health.takeDueFollowUps().forEach(container.notifier::showFollowUp)
                    container.reminders.reconcile()
                }
                ACTION_ENDED -> if (effectId > 0) {
                    container.notifier.cancelFollowUp(effectId)
                    container.health.endEffect(effectId)
                }
                ACTION_ONGOING -> if (effectId > 0) {
                    container.notifier.cancelFollowUp(effectId)
                    container.health.stillOngoing(effectId)
                }
            }
        }
    }

    companion object {
        const val ACTION_DUE = "com.dosana.app.action.FOLLOW_UP_DUE"
        const val ACTION_ENDED = "com.dosana.app.action.FOLLOW_UP_ENDED"
        const val ACTION_ONGOING = "com.dosana.app.action.FOLLOW_UP_ONGOING"
        const val EXTRA_EFFECT = "effectId"
    }
}

/** Reprograma la próxima alarma tras reiniciar, cambiar la hora o actualizar la app. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // El receptor es exportado: solo se atienden las acciones del sistema declaradas.
        if (intent.action !in HANDLED_ACTIONS) return
        val container = context.container
        runAsync { container.reminders.reconcile() }
    }

    private companion object {
        val HANDLED_ACTIONS =
            setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_LOCKED_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
            )
    }
}
