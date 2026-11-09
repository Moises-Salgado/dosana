package com.farmatrack.app.domain

import com.farmatrack.app.data.db.DoseLog
import com.farmatrack.app.data.db.DoseStatus
import com.farmatrack.app.data.db.Medication
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

data class AdherenceStats(val expected: Int, val taken: Int, val skipped: Int) {
    val missed: Int get() = (expected - taken - skipped).coerceAtLeast(0)

    /** Porcentaje de tomas realizadas sobre las esperadas; null si no había tomas esperadas. */
    val percent: Int? get() = if (expected == 0) null else (taken * 100.0 / expected).roundToInt()

    val fraction: Float get() = if (expected == 0) 0f else taken.toFloat() / expected

    operator fun plus(other: AdherenceStats) =
        AdherenceStats(expected + other.expected, taken + other.taken, skipped + other.skipped)

    companion object {
        val EMPTY = AdherenceStats(0, 0, 0)
    }
}

data class PeriodAdherence(val from: LocalDate, val to: LocalDate, val stats: AdherenceStats)

object Adherence {
    /** Adherencia del día: tomas registradas sobre el total programado para hoy. */
    fun forDay(
        medications: List<Medication>,
        logs: List<DoseLog>,
        date: LocalDate,
    ): AdherenceStats {
        val dayLogs = logs.filter { it.date == date }
        val keys = Schedule.dosesOn(medications, date).map { it.key }.toSet() + dayLogs.map { it.key }
        val byKey = dayLogs.associateBy { it.key }
        return count(keys, byKey)
    }

    /**
     * Adherencia en un rango de fechas. Una toma cuenta como esperada si su hora ya pasó
     * (o si fue registrada). Las tomas registradas fuera del horario actual también cuentan,
     * así un cambio de horario no borra el historial.
     */
    fun forRange(
        medications: List<Medication>,
        logs: List<DoseLog>,
        from: LocalDate,
        to: LocalDate,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
        medicationId: Long? = null,
    ): AdherenceStats {
        val meds = if (medicationId == null) medications else medications.filter { it.id == medicationId }
        val rangeLogs =
            logs.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
                .filter { medicationId == null || it.medicationId == medicationId }
        val byKey = rangeLogs.associateBy { it.key }
        val keys = mutableSetOf<DoseKey>()
        var date = from
        while (!date.isAfter(to)) {
            Schedule.dosesOn(meds, date)
                .filter { !date.isBefore(Schedule.firstDay(it.medication, zone)) }
                .filter { !it.dateTime.isAfter(now) }
                .forEach { keys += it.key }
            date = date.plusDays(1)
        }
        keys += rangeLogs.map { it.key }
        return count(keys, byKey)
    }

    /** Divide el periodo en semanas de 7 días que terminan en [to]. */
    fun byWeek(
        medications: List<Medication>,
        logs: List<DoseLog>,
        weeks: Int,
        to: LocalDate,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<PeriodAdherence> =
        (weeks - 1 downTo 0).map { index ->
            val end = to.minusDays(index * 7L)
            val start = end.minusDays(6)
            PeriodAdherence(start, end, forRange(medications, logs, start, end, now, zone))
        }

    /** Fin del día, útil cuando se calcula un rango completo ya pasado. */
    fun endOf(date: LocalDate): LocalDateTime = LocalDateTime.of(date, LocalTime.MAX)

    private fun count(keys: Set<DoseKey>, byKey: Map<DoseKey, DoseLog>): AdherenceStats {
        var taken = 0
        var skipped = 0
        keys.forEach { key ->
            when (byKey[key]?.status) {
                DoseStatus.TAKEN -> taken++
                DoseStatus.SKIPPED -> skipped++
                null -> Unit
            }
        }
        return AdherenceStats(keys.size, taken, skipped)
    }
}
