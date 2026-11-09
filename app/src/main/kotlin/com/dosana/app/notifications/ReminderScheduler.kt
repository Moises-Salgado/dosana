package com.dosana.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.dosana.app.data.db.AppDatabase
import com.dosana.app.data.prefs.SettingsRepository
import com.dosana.app.domain.DoseKey
import com.dosana.app.domain.PlannedDose
import com.dosana.app.domain.ReminderPlan
import com.dosana.app.widget.DosanaWidget
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.util.Objects

/**
 * Mantiene como máximo una alarma exacta pendiente para las tomas (la próxima, sea un aviso
 * nuevo o un re-aviso) y otra para el seguimiento de síntomas. Se vuelve a calcular (reconcile)
 * al abrir la app, al cambiar el tratamiento, al registrar una toma, tras disparar una alarma
 * y al reiniciar el teléfono o cambiar la hora.
 */
class ReminderScheduler(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val clock: () -> Clock,
) {
    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun reconcile(after: LocalDateTime? = null) {
        val c = clock()
        val now = after ?: LocalDateTime.now(c)
        val prefs = settings.reminderSettings()
        val meds = db.medicationDao().getActive()
        val logs = db.doseLogDao().getRange(now.toLocalDate().minusDays(2), now.toLocalDate().plusDays(HORIZON_DAYS + 1L))
        val next = ReminderPlan.next(meds, logs, now, prefs.repeatMinutes, prefs.repeatCount, HORIZON_DAYS)
        if (next == null) {
            alarmManager.cancel(alarm(ACTION_DUE_REQUEST, DoseAlarmReceiver.ACTION_DUE, 0L))
        } else {
            val triggerAt = next.at.atZone(c.zone).toInstant().toEpochMilli()
            setAlarm(triggerAt, alarm(ACTION_DUE_REQUEST, DoseAlarmReceiver.ACTION_DUE, triggerAt))
        }

        val followUp = db.sideEffectDao().getPendingFollowUps().mapNotNull { it.followUpAt }.minOrNull()
        val followUpIntent = followUpAlarm()
        if (followUp == null) {
            alarmManager.cancel(followUpIntent)
        } else {
            // Si ya venció (p. ej. el teléfono estaba apagado), se pregunta en unos segundos.
            val at = maxOf(followUp.toEpochMilli(), Instant.now(c).plusSeconds(5).toEpochMilli())
            setAlarm(at, followUpIntent)
        }
        // El widget muestra las tomas del día: se actualiza con cada cambio.
        DosanaWidget.refresh(context)
    }

    /** Tomas sin registrar cuyo aviso (o re-aviso) cayó entre [from] y ahora. */
    suspend fun dueAlerts(from: Instant): List<Pair<PlannedDose, Int>> {
        val c = clock()
        val now = LocalDateTime.now(c)
        val start = LocalDateTime.ofInstant(from, c.zone).minusSeconds(1)
        val prefs = settings.reminderSettings()
        val meds = db.medicationDao().getActive()
        val logs = db.doseLogDao().getRange(start.toLocalDate().minusDays(1), now.toLocalDate())
        return ReminderPlan.dueBetween(meds, logs, start, now.plusMinutes(1), prefs.repeatMinutes, prefs.repeatCount)
    }

    fun snooze(key: DoseKey, minutes: Long = SNOOZE_MINUTES) {
        val triggerAt = Instant.now(clock()).plusSeconds(minutes * 60).toEpochMilli()
        val intent =
            Intent(context, DoseAlarmReceiver::class.java)
                .setAction(DoseAlarmReceiver.ACTION_SNOOZED)
                .putDoseKey(key)
        val pending =
            PendingIntent.getBroadcast(
                context,
                Objects.hash("snooze", Notifier.notificationId(key)),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        setAlarm(triggerAt, pending)
    }

    /** Aviso de prueba que recorre el camino real (alarma → receptor → notificación). */
    fun scheduleTest(seconds: Long = 60) {
        val triggerAt = Instant.now(clock()).plusSeconds(seconds).toEpochMilli()
        setAlarm(triggerAt, alarm(TEST_REQUEST, DoseAlarmReceiver.ACTION_TEST, triggerAt))
    }

    private fun setAlarm(triggerAt: Long, pending: PendingIntent) {
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            // Sin permiso de alarmas exactas: Android puede retrasarla unos minutos.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    private fun alarm(requestCode: Int, action: String, triggerAt: Long): PendingIntent {
        val intent =
            Intent(context, DoseAlarmReceiver::class.java)
                .setAction(action)
                .putExtra(DoseAlarmReceiver.EXTRA_TRIGGER_AT, triggerAt)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun followUpAlarm(): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            FOLLOW_UP_REQUEST,
            Intent(context, SymptomFollowUpReceiver::class.java).setAction(SymptomFollowUpReceiver.ACTION_DUE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val SNOOZE_MINUTES = 10L
        private const val HORIZON_DAYS = 8
        private const val ACTION_DUE_REQUEST = 1001
        private const val FOLLOW_UP_REQUEST = 1002
        private const val TEST_REQUEST = 1003
    }
}
