package com.dosana.app.domain

import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.Medication
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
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

/** Tramo en que se divide el periodo del reporte para el gráfico de evolución. */
enum class TrendUnit { WEEK, MONTH }

data class AdherenceTrend(val unit: TrendUnit, val periods: List<PeriodAdherence>)

object Adherence {
    /** Adherencia del día: tomas registradas sobre el total programado para hoy. */
    fun forDay(
        medications: List<Medication>,
        logs: List<DoseLog>,
        date: LocalDate,
    ): AdherenceStats {
        val asNeeded = asNeededIds(medications)
        val dayLogs = logs.filter { it.date == date && it.medicationId !in asNeeded }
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
        val asNeeded = asNeededIds(medications)
        val rangeLogs =
            logs.filter { !it.date.isBefore(from) && !it.date.isAfter(to) && it.medicationId !in asNeeded }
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

    /** Hasta 12 semanas el gráfico va por semana; periodos más largos van por mes. */
    const val MAX_WEEKLY_DAYS = 84

    /**
     * Divide [from]..[to] para el gráfico: semanas de 7 días que terminan en [to] (la primera
     * puede ser más corta) o, si el periodo supera [MAX_WEEKLY_DAYS], meses calendario recortados
     * a los extremos del periodo.
     */
    fun trend(
        medications: List<Medication>,
        logs: List<DoseLog>,
        from: LocalDate,
        to: LocalDate,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): AdherenceTrend {
        val days = ChronoUnit.DAYS.between(from, to) + 1
        return if (days <= MAX_WEEKLY_DAYS) {
            val periods = mutableListOf<PeriodAdherence>()
            var end = to
            while (!end.isBefore(from)) {
                val start = maxOf(from, end.minusDays(6))
                periods += PeriodAdherence(start, end, forRange(medications, logs, start, end, now, zone))
                end = start.minusDays(1)
            }
            AdherenceTrend(TrendUnit.WEEK, periods.reversed())
        } else {
            val periods = mutableListOf<PeriodAdherence>()
            var month = YearMonth.from(from)
            val last = YearMonth.from(to)
            while (!month.isAfter(last)) {
                val start = maxOf(from, month.atDay(1))
                val end = minOf(to, month.atEndOfMonth())
                periods += PeriodAdherence(start, end, forRange(medications, logs, start, end, now, zone))
                month = month.plusMonths(1)
            }
            AdherenceTrend(TrendUnit.MONTH, periods)
        }
    }

    /** Hasta cuántos días atrás se cuenta una racha. */
    const val STREAK_WINDOW_DAYS = 120L

    /**
     * Días seguidos con todas las tomas registradas, terminando hoy si el día ya está completo
     * (todas sus tomas, también las de más tarde) o ayer si no. Los días sin tomas programadas no
     * cortan la racha. Se miran como máximo [window] días hacia atrás.
     */
    fun streak(
        medications: List<Medication>,
        logs: List<DoseLog>,
        today: LocalDate,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
        window: Long = STREAK_WINDOW_DAYS,
    ): Int {
        val from = today.minusDays(window)
        val todayStats = forRange(medications, logs, today, today, endOf(today), zone)
        var day = if (todayStats.expected > 0 && todayStats.taken == todayStats.expected) today else today.minusDays(1)
        var streak = 0
        while (streak < window && !day.isBefore(from)) {
            val stats = forRange(medications, logs, day, day, now, zone)
            if (stats.expected > 0) {
                if (stats.taken < stats.expected) break
                streak++
            }
            day = day.minusDays(1)
        }
        return streak
    }

    /**
     * Racha más larga dentro de los últimos [window] días. Hoy suma solo si ya está completo y,
     * si aún no lo está, no corta la racha que venía de ayer.
     */
    fun bestStreak(
        medications: List<Medication>,
        logs: List<DoseLog>,
        today: LocalDate,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
        window: Long = STREAK_WINDOW_DAYS,
    ): Int {
        var best = 0
        var run = 0
        var day = today.minusDays(window)
        while (!day.isAfter(today)) {
            val stats = forRange(medications, logs, day, day, if (day == today) endOf(today) else now, zone)
            when {
                stats.expected == 0 -> Unit
                stats.taken == stats.expected -> {
                    run++
                    best = maxOf(best, run)
                }
                day != today -> run = 0
            }
            day = day.plusDays(1)
        }
        return best
    }

    /** Los SOS no tienen tomas esperadas: no cuentan para la adherencia. */
    private fun asNeededIds(medications: List<Medication>): Set<Long> =
        medications.filter { Schedule.isAsNeeded(it) }.map { it.id }.toSet()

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
