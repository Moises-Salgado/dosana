package com.dosana.app.domain

import com.dosana.app.data.db.Days
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.ScheduleType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Momento del día en que se agrupan las tomas en la pantalla "Hoy". */
enum class DayPeriod {
    MORNING,
    AFTERNOON,
    NIGHT,
    ;

    companion object {
        fun of(time: LocalTime): DayPeriod =
            when (time.hour) {
                in 5..11 -> MORNING
                in 12..18 -> AFTERNOON
                else -> NIGHT
            }
    }
}

/** Una toma planificada: un medicamento en una fecha y hora concretas. */
data class PlannedDose(
    val medication: Medication,
    val date: LocalDate,
    val time: LocalTime,
) {
    val minuteOfDay: Int get() = time.hour * 60 + time.minute
    val dateTime: LocalDateTime get() = LocalDateTime.of(date, time)
    val key: DoseKey get() = DoseKey(medication.id, date, minuteOfDay)

    /** Cantidad de esta toma (considera dosis por horario y dosis escalonada). */
    val amount: Double get() = Schedule.amountFor(medication, date, time)
}

data class DoseKey(val medicationId: Long, val date: LocalDate, val minuteOfDay: Int) {
    val time: LocalTime get() = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
}

val DoseLog.key: DoseKey get() = DoseKey(medicationId, date, minuteOfDay)

enum class DoseState {
    PENDING,

    /** Del día actual y pasada la hora (más el margen). */
    LATE,
    TAKEN,
    SKIPPED,

    /** De un día anterior y sin registro. */
    MISSED,
}

/** Toma con su estado calculado. */
data class DoseItem(
    val dose: PlannedDose,
    val log: DoseLog?,
    val state: DoseState,
)

object Schedule {
    /** Margen tras la hora programada antes de marcar una toma como atrasada. */
    const val LATE_AFTER_MINUTES = 30L

    fun firstDay(medication: Medication, zone: ZoneId = ZoneId.systemDefault()): LocalDate {
        val created = medication.createdAt.atZone(zone).toLocalDate()
        return if (medication.startDate.isBefore(created)) created else medication.startDate
    }

    fun isAsNeeded(medication: Medication): Boolean = medication.scheduleType == ScheduleType.AS_NEEDED

    fun isScheduledOn(medication: Medication, date: LocalDate): Boolean {
        if (!medication.active || isAsNeeded(medication) || medication.times.isEmpty()) return false
        if (date.isBefore(medication.startDate)) return false
        val end = medication.endDate
        if (end != null && date.isAfter(end)) return false
        val sinceStart = ChronoUnit.DAYS.between(medication.startDate, date)
        return when (medication.scheduleType) {
            ScheduleType.DAILY -> Days.contains(medication.daysMask, date.dayOfWeek)
            ScheduleType.EVERY_N_DAYS -> sinceStart % medication.intervalDays.coerceAtLeast(1) == 0L
            ScheduleType.CYCLE -> {
                val period = (medication.cycleOnDays + medication.cycleOffDays).coerceAtLeast(1)
                sinceStart % period < medication.cycleOnDays
            }
            ScheduleType.AS_NEEDED -> false
        }
    }

    /**
     * Dosis base vigente en [date]: el último escalón de la dosis escalonada que ya comenzó,
     * o la dosis habitual si no hay escalones vigentes.
     */
    fun baseAmountOn(medication: Medication, date: LocalDate): Double =
        medication.taperSteps.lastOrNull { !it.from.isAfter(date) }?.amount ?: medication.doseAmount

    /** Las dosis por horario tienen prioridad; el resto usa la dosis base del día. */
    fun amountFor(medication: Medication, date: LocalDate, time: LocalTime): Double =
        medication.timeDoses[time] ?: baseAmountOn(medication, date)

    fun dosesOn(medications: List<Medication>, date: LocalDate): List<PlannedDose> =
        medications
            .filter { isScheduledOn(it, date) }
            .flatMap { med -> med.times.distinct().map { PlannedDose(med, date, it) } }
            .sortedWith(compareBy({ it.time }, { it.medication.name.lowercase() }))

    fun stateOf(dose: PlannedDose, log: DoseLog?, now: LocalDateTime): DoseState =
        when (log?.status) {
            DoseStatus.TAKEN -> DoseState.TAKEN
            DoseStatus.SKIPPED -> DoseState.SKIPPED
            null ->
                when {
                    dose.date.isBefore(now.toLocalDate()) && now.isAfter(dose.dateTime.plusHours(MISSED_AFTER_HOURS)) ->
                        DoseState.MISSED
                    now.isAfter(dose.dateTime.plusMinutes(LATE_AFTER_MINUTES)) -> DoseState.LATE
                    else -> DoseState.PENDING
                }
        }

    /** Una toma de ayer en la noche sigue "atrasada" (no perdida) durante este margen. */
    private const val MISSED_AFTER_HOURS = 6L

    fun itemsOn(
        medications: List<Medication>,
        logs: List<DoseLog>,
        date: LocalDate,
        now: LocalDateTime,
    ): List<DoseItem> {
        val byKey = logs.associateBy { it.key }
        return dosesOn(medications, date).map { dose ->
            val log = byKey[dose.key]
            DoseItem(dose, log, stateOf(dose, log, now))
        }
    }

    /**
     * Próxima toma estrictamente posterior a [after] que aún no se haya registrado.
     * Devuelve todas las tomas que caen en ese mismo minuto (se notifican juntas).
     */
    fun nextDoses(
        medications: List<Medication>,
        logs: List<DoseLog>,
        after: LocalDateTime,
        horizonDays: Int = 8,
    ): List<PlannedDose> {
        val logged = logs.map { it.key }.toSet()
        for (offset in 0..horizonDays) {
            val date = after.toLocalDate().plusDays(offset.toLong())
            val upcoming =
                dosesOn(medications, date)
                    .filter { it.dateTime.isAfter(after) && it.key !in logged }
            if (upcoming.isNotEmpty()) {
                val first = upcoming.minOf { it.dateTime }
                return upcoming.filter { it.dateTime == first }
            }
        }
        return emptyList()
    }

    /** Tomas SOS registradas de un medicamento en un día. */
    fun asNeededTakenOn(medication: Medication, logs: List<DoseLog>, date: LocalDate): List<DoseLog> =
        logs.filter { it.medicationId == medication.id && it.date == date && it.status == DoseStatus.TAKEN }
            .sortedBy { it.minuteOfDay }
}

/**
 * Plan de avisos: el aviso de cada toma y sus re-avisos mientras siga sin registrarse.
 * Es determinista (no guarda estado): se calcula a partir de los horarios y los registros.
 */
object ReminderPlan {
    /** Un momento de aviso con las tomas que lo comparten. [repeat] = 0 es el aviso original. */
    data class Alert(val at: LocalDateTime, val doses: List<PlannedDose>, val repeat: Int)

    private fun alertTimes(dose: PlannedDose, everyMinutes: Int, count: Int): List<Pair<LocalDateTime, Int>> {
        val repeats = if (everyMinutes <= 0) 0 else count.coerceAtLeast(0)
        return (0..repeats).map { k -> dose.dateTime.plusMinutes(k.toLong() * everyMinutes) to k }
    }

    /** Próximo momento estrictamente posterior a [after] en que hay que avisar algo. */
    fun next(
        medications: List<Medication>,
        logs: List<DoseLog>,
        after: LocalDateTime,
        everyMinutes: Int,
        count: Int,
        horizonDays: Int = 8,
    ): Alert? {
        val logged = logs.map { it.key }.toSet()
        // Desde ayer: un re-aviso puede caer después de medianoche.
        val start = after.toLocalDate().minusDays(1)
        val candidates =
            (0..horizonDays + 1).flatMap { offset ->
                Schedule.dosesOn(medications, start.plusDays(offset.toLong()))
                    .filter { it.key !in logged }
                    .flatMap { dose -> alertTimes(dose, everyMinutes, count).map { (at, k) -> Triple(at, dose, k) } }
            }.filter { it.first.isAfter(after) }
        val first = candidates.minByOrNull { it.first } ?: return null
        val same = candidates.filter { it.first == first.first }
        return Alert(first.first, same.map { it.second }, same.minOf { it.third })
    }

    /** Tomas sin registrar con un aviso en (from, to]: lo que hay que notificar cuando suena la alarma. */
    fun dueBetween(
        medications: List<Medication>,
        logs: List<DoseLog>,
        from: LocalDateTime,
        to: LocalDateTime,
        everyMinutes: Int,
        count: Int,
    ): List<Pair<PlannedDose, Int>> {
        val logged = logs.map { it.key }.toSet()
        val days = generateSequence(from.toLocalDate().minusDays(1)) { it.plusDays(1) }.takeWhile { !it.isAfter(to.toLocalDate()) }
        return days.flatMap { Schedule.dosesOn(medications, it) }
            .filter { it.key !in logged }
            .mapNotNull { dose ->
                alertTimes(dose, everyMinutes, count).lastOrNull { (at, _) -> at.isAfter(from) && !at.isAfter(to) }
                    ?.let { (_, k) -> dose to k }
            }.toList()
    }
}
