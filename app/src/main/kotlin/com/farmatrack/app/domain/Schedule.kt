package com.farmatrack.app.domain

import com.farmatrack.app.data.db.Days
import com.farmatrack.app.data.db.DoseLog
import com.farmatrack.app.data.db.DoseStatus
import com.farmatrack.app.data.db.Medication
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Momento del día en que se agrupan las tomas en la pantalla "Hoy". */
enum class DayPeriod(val label: String, val range: String) {
    MORNING("Mañana", "05:00 – 11:59"),
    AFTERNOON("Tarde", "12:00 – 18:59"),
    NIGHT("Noche", "19:00 – 04:59"),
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
}

data class DoseKey(val medicationId: Long, val date: LocalDate, val minuteOfDay: Int)

val DoseLog.key: DoseKey get() = DoseKey(medicationId, date, minuteOfDay)

enum class DoseState { PENDING, LATE, TAKEN, SKIPPED }

/** Toma del día con su estado calculado. */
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

    fun isScheduledOn(medication: Medication, date: LocalDate): Boolean {
        if (!medication.active || medication.times.isEmpty()) return false
        if (date.isBefore(medication.startDate)) return false
        val end = medication.endDate
        if (end != null && date.isAfter(end)) return false
        return Days.contains(medication.daysMask, date.dayOfWeek)
    }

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
                if (now.isAfter(dose.dateTime.plusMinutes(LATE_AFTER_MINUTES))) DoseState.LATE else DoseState.PENDING
        }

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
}
