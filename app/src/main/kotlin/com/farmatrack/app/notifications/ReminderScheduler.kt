package com.farmatrack.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.farmatrack.app.data.db.AppDatabase
import com.farmatrack.app.domain.DoseKey
import com.farmatrack.app.domain.PlannedDose
import com.farmatrack.app.domain.Schedule
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Objects

/**
 * Mantiene una sola alarma exacta pendiente: la de la próxima toma. Se vuelve a calcular
 * (reconcile) al abrir la app, al cambiar el tratamiento, al registrar una toma, tras
 * disparar una alarma y al reiniciar el teléfono o cambiar la hora.
 */
class ReminderScheduler(
    private val context: Context,
    private val db: AppDatabase,
    private val clock: () -> Clock,
) {
    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun reconcile(after: LocalDateTime? = null) {
        val c = clock()
        val now = after ?: LocalDateTime.now(c)
        val meds = db.medicationDao().getActive()
        val logs = db.doseLogDao().getRange(now.toLocalDate(), now.toLocalDate().plusDays(HORIZON_DAYS + 1L))
        val next = Schedule.nextDoses(meds, logs, now, HORIZON_DAYS)
        val pending = mainAlarm()
        if (next.isEmpty()) {
            alarmManager.cancel(pending)
            return
        }
        val triggerAt = next.first().dateTime.atZone(c.zone).toInstant().toEpochMilli()
        setAlarm(triggerAt, mainAlarm(triggerAt))
    }

    /** Tomas pendientes que debían avisarse entre [from] y ahora (por si la alarma llegó tarde). */
    suspend fun dueDoses(from: Instant): List<PlannedDose> {
        val c = clock()
        val zone: ZoneId = c.zone
        val now = LocalDateTime.now(c)
        val start = LocalDateTime.ofInstant(from, zone)
        val meds = db.medicationDao().getActive()
        val logs = db.doseLogDao().getRange(start.toLocalDate(), now.toLocalDate())
        val logged = logs.map { DoseKey(it.medicationId, it.date, it.minuteOfDay) }.toSet()
        val days = generateSequence(start.toLocalDate()) { it.plusDays(1) }.takeWhile { !it.isAfter(now.toLocalDate()) }
        return days.flatMap { Schedule.dosesOn(meds, it) }
            .filter { !it.dateTime.isBefore(start) && !it.dateTime.isAfter(now.plusMinutes(1)) && it.key !in logged }
            .toList()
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

    private fun setAlarm(triggerAt: Long, pending: PendingIntent) {
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            // Sin permiso de alarmas exactas: Android puede retrasarla unos minutos.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    private fun mainAlarm(triggerAt: Long = 0L): PendingIntent {
        val intent =
            Intent(context, DoseAlarmReceiver::class.java)
                .setAction(DoseAlarmReceiver.ACTION_DUE)
                .putExtra(DoseAlarmReceiver.EXTRA_TRIGGER_AT, triggerAt)
        return PendingIntent.getBroadcast(
            context,
            MAIN_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val SNOOZE_MINUTES = 10L
        private const val HORIZON_DAYS = 8
        private const val MAIN_REQUEST_CODE = 1001
    }
}
