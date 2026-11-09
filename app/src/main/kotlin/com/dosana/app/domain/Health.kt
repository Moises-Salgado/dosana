package com.dosana.app.domain

import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.MeasureContext
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.SideEffect
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.LocalDate

/** Unidades de presentación; en la base de datos todo se guarda en mmHg, mg/dL, kg, lpm, °C y %. */
data class HealthUnits(val glucoseMmol: Boolean = false, val imperial: Boolean = false)

/** Clasificación orientativa de una medición (no es un diagnóstico). */
enum class HealthLevel { LOW, NORMAL, ELEVATED, HIGH, CRITICAL }

object Health {
    private const val MG_PER_MMOL = 18.016

    fun unit(type: MeasurementType, units: HealthUnits, lang: Lang = Lang.current()): String =
        when (type) {
            MeasurementType.BLOOD_PRESSURE -> "mmHg"
            MeasurementType.GLUCOSE -> if (units.glucoseMmol) "mmol/L" else "mg/dL"
            MeasurementType.WEIGHT -> if (units.imperial) "lb" else "kg"
            MeasurementType.HEART_RATE -> tr(lang, "lpm", "bpm", "bpm")
            MeasurementType.TEMPERATURE -> if (units.imperial) "°F" else "°C"
            MeasurementType.OXYGEN -> "%"
        }

    /** Canónico → unidad de presentación. */
    fun toDisplay(type: MeasurementType, value: Double, units: HealthUnits): Double =
        when (type) {
            MeasurementType.GLUCOSE -> if (units.glucoseMmol) value / MG_PER_MMOL else value
            MeasurementType.WEIGHT -> if (units.imperial) value * 2.20462 else value
            MeasurementType.TEMPERATURE -> if (units.imperial) value * 9 / 5 + 32 else value
            else -> value
        }

    /** Unidad de presentación → canónico. */
    fun fromDisplay(type: MeasurementType, value: Double, units: HealthUnits): Double =
        when (type) {
            MeasurementType.GLUCOSE -> if (units.glucoseMmol) value * MG_PER_MMOL else value
            MeasurementType.WEIGHT -> if (units.imperial) value / 2.20462 else value
            MeasurementType.TEMPERATURE -> if (units.imperial) (value - 32) * 5 / 9 else value
            else -> value
        }

    private fun decimals(type: MeasurementType, units: HealthUnits): Int =
        when (type) {
            MeasurementType.GLUCOSE -> if (units.glucoseMmol) 1 else 0
            MeasurementType.WEIGHT, MeasurementType.TEMPERATURE -> 1
            else -> 0
        }

    private fun number(value: Double, digits: Int, lang: Lang): String {
        val text = BigDecimal(value).setScale(digits, RoundingMode.HALF_UP).toPlainString()
        return if (lang == Lang.EN) text else text.replace('.', ',')
    }

    /** "128/82 mmHg", "5,6 mmol/L", "72 lpm". */
    fun format(m: Measurement, units: HealthUnits, lang: Lang = Lang.current(), withUnit: Boolean = true): String {
        val digits = decimals(m.type, units)
        val main = number(toDisplay(m.type, m.value, units), digits, lang)
        val text =
            if (m.type == MeasurementType.BLOOD_PRESSURE && m.value2 != null) {
                "$main/${number(m.value2, 0, lang)}"
            } else {
                main
            }
        return if (withUnit) "$text ${unit(m.type, units, lang)}" else text
    }

    fun formatValue(type: MeasurementType, canonical: Double, units: HealthUnits, lang: Lang = Lang.current()): String =
        number(toDisplay(type, canonical, units), decimals(type, units), lang)

    /**
     * Rangos de referencia generales para adultos (presión según AHA; glucosa según ADA).
     * Las metas personales las define el médico; la app solo orienta.
     */
    fun assess(m: Measurement): HealthLevel? =
        when (m.type) {
            MeasurementType.BLOOD_PRESSURE -> {
                val sys = m.value
                val dia = m.value2 ?: 0.0
                when {
                    sys >= 180 || dia >= 120 -> HealthLevel.CRITICAL
                    sys < 90 || (m.value2 != null && dia < 60) -> HealthLevel.LOW
                    sys >= 130 || dia >= 80 -> HealthLevel.HIGH
                    sys >= 120 -> HealthLevel.ELEVATED
                    else -> HealthLevel.NORMAL
                }
            }
            MeasurementType.GLUCOSE -> {
                val v = m.value
                when {
                    v < 54 || v >= 300 -> HealthLevel.CRITICAL
                    v < 70 -> HealthLevel.LOW
                    m.context == MeasureContext.FASTING ->
                        when {
                            v >= 126 -> HealthLevel.HIGH
                            v >= 100 -> HealthLevel.ELEVATED
                            else -> HealthLevel.NORMAL
                        }
                    else ->
                        when {
                            v >= 200 -> HealthLevel.HIGH
                            v >= 140 -> HealthLevel.ELEVATED
                            else -> HealthLevel.NORMAL
                        }
                }
            }
            MeasurementType.HEART_RATE ->
                when {
                    m.value < 40 || m.value > 150 -> HealthLevel.CRITICAL
                    m.value < 50 -> HealthLevel.LOW
                    m.value > 120 -> HealthLevel.HIGH
                    m.value > 100 -> HealthLevel.ELEVATED
                    else -> HealthLevel.NORMAL
                }
            MeasurementType.TEMPERATURE ->
                when {
                    m.value < 35.0 || m.value >= 40.0 -> HealthLevel.CRITICAL
                    m.value >= 38.0 -> HealthLevel.HIGH
                    m.value >= 37.5 -> HealthLevel.ELEVATED
                    else -> HealthLevel.NORMAL
                }
            MeasurementType.OXYGEN ->
                when {
                    m.value < 92 -> HealthLevel.CRITICAL
                    m.value < 95 -> HealthLevel.LOW
                    else -> HealthLevel.NORMAL
                }
            MeasurementType.WEIGHT -> null
        }

    fun levelLabel(level: HealthLevel, type: MeasurementType, lang: Lang = Lang.current()): String =
        when (level) {
            HealthLevel.LOW -> tr(lang, "Bajo", "Low", "Baixo")
            HealthLevel.NORMAL -> tr(lang, "Normal", "Normal", "Normal")
            HealthLevel.ELEVATED ->
                if (type == MeasurementType.TEMPERATURE) tr(lang, "Febrícula", "Low-grade fever", "Febrícula") else tr(lang, "Elevado", "Elevated", "Elevado")
            HealthLevel.HIGH ->
                if (type == MeasurementType.TEMPERATURE) tr(lang, "Fiebre", "Fever", "Febre") else tr(lang, "Alto", "High", "Alto")
            HealthLevel.CRITICAL -> tr(lang, "Busca atención", "Seek care", "Procure atendimento")
        }

    /** Resumen de un tipo de medición en un periodo, en unidades canónicas. */
    data class Summary(
        val type: MeasurementType,
        val count: Int,
        val latest: Measurement,
        val average: Double,
        val average2: Double?,
        val min: Double,
        val max: Double,
        val outOfRange: Int,
    )

    fun summarize(measurements: List<Measurement>): List<Summary> =
        measurements.groupBy { it.type }.map { (type, list) ->
            val sorted = list.sortedBy { it.takenAt }
            Summary(
                type = type,
                count = list.size,
                latest = sorted.last(),
                average = list.map { it.value }.average(),
                average2 = list.mapNotNull { it.value2 }.takeIf { it.isNotEmpty() }?.average(),
                min = list.minOf { it.value },
                max = list.maxOf { it.value },
                outOfRange = list.count { val l = assess(it); l != null && l != HealthLevel.NORMAL },
            )
        }.sortedBy { it.type.ordinal }
}

/** Promedios del registro diario en un periodo. Escalas: ánimo/energía/sueño 1–5, dolor 0–10. */
data class CheckInSummary(val days: Int, val mood: Double?, val energy: Double?, val sleep: Double?, val pain: Double?)

/**
 * Un síntoma que suele aparecer poco después de tomar un medicamento. Si otros medicamentos se
 * toman a la vez y explican exactamente los mismos episodios, van en [together]: el patrón no
 * permite saber cuál de ellos se asocia al síntoma.
 */
data class SymptomPattern(
    val symptom: String,
    val medication: Medication,
    /** Veces que se registró el síntoma en el periodo analizado. */
    val occurrences: Int,
    /** De ellas, cuántas ocurrieron dentro de la ventana tras una toma. */
    val afterDose: Int,
    val windowHours: Int,
    val together: List<Medication> = emptyList(),
) {
    val share: Double get() = if (occurrences == 0) 0.0 else afterDose.toDouble() / occurrences

    val medications: List<Medication> get() = listOf(medication) + together

    /** "Losartán", "Losartán y Metformina", "Losartán, Metformina y Omeprazol". */
    fun medicationNames(lang: Lang = Lang.current()): String {
        val names = medications.map { it.displayName() }
        return if (names.size == 1) names.single() else names.dropLast(1).joinToString(", ") + Words.and(lang) + names.last()
    }
}

enum class Trend { UP, DOWN, STABLE }

object Patterns {
    fun summarizeCheckIns(checkIns: List<CheckIn>): CheckInSummary =
        CheckInSummary(
            days = checkIns.size,
            mood = checkIns.mapNotNull { it.mood }.averageOrNull(),
            energy = checkIns.mapNotNull { it.energy }.averageOrNull(),
            sleep = checkIns.mapNotNull { it.sleep }.averageOrNull(),
            pain = checkIns.mapNotNull { it.pain }.averageOrNull(),
        )

    /** Compara los últimos 7 días con los 7 anteriores; null si no hay datos en ambos tramos. */
    fun trend(checkIns: List<CheckIn>, today: LocalDate, selector: (CheckIn) -> Int?): Trend? {
        val recent = checkIns.filter { !it.date.isBefore(today.minusDays(6)) && !it.date.isAfter(today) }.mapNotNull(selector)
        val previous = checkIns.filter { !it.date.isBefore(today.minusDays(13)) && it.date.isBefore(today.minusDays(6)) }.mapNotNull(selector)
        if (recent.isEmpty() || previous.isEmpty()) return null
        val diff = recent.average() - previous.average()
        return when {
            diff >= 0.5 -> Trend.UP
            diff <= -0.5 -> Trend.DOWN
            else -> Trend.STABLE
        }
    }

    /**
     * Síntomas que aparecen repetidamente entre 0 y [windowHours] horas después de una toma
     * registrada del mismo medicamento. Exige al menos [minAfterDose] coincidencias y que
     * representen al menos [minShare] de las veces que apareció el síntoma.
     */
    fun symptomAfterDose(
        effects: List<SideEffect>,
        logs: List<DoseLog>,
        medications: List<Medication>,
        windowHours: Int = 4,
        minAfterDose: Int = 3,
        minShare: Double = 0.6,
    ): List<SymptomPattern> {
        val takenByMed = logs.filter { it.status == DoseStatus.TAKEN }.groupBy { it.medicationId }
        val window = Duration.ofHours(windowHours.toLong())
        return effects.groupBy { it.symptom.trim().lowercase() }
            .filter { it.value.size >= minAfterDose }
            .flatMap { (_, group) ->
                medications
                    .map { med ->
                        val doses = takenByMed[med.id].orEmpty().map { it.actionAt }
                        val hits =
                            group.indices.filter { i ->
                                val at0 = group[i].occurredAt
                                doses.any { at -> !at.isAfter(at0) && Duration.between(at, at0) <= window }
                            }.toSet()
                        med to hits
                    }.filter { (_, hits) -> hits.size >= minAfterDose && hits.size.toDouble() / group.size >= minShare }
                    // Medicamentos que se toman juntos explican los mismos episodios: una sola línea.
                    .groupBy({ it.second }, { it.first })
                    .map { (hits, meds) ->
                        SymptomPattern(group.first().symptom.trim(), meds.first(), group.size, hits.size, windowHours, together = meds.drop(1))
                    }
            }.sortedWith(compareByDescending<SymptomPattern> { it.share }.thenByDescending { it.afterDose })
    }

    /** Duración de un episodio, si se registró el término. */
    fun duration(effect: SideEffect): Duration? = effect.endedAt?.let { Duration.between(effect.occurredAt, it) }?.takeIf { !it.isNegative }

    /** "45 min", "3 h", "2 días". */
    fun formatDuration(duration: Duration, lang: Lang = Lang.current()): String {
        val minutes = duration.toMinutes()
        return when {
            minutes < 60 -> "$minutes min"
            minutes < 48 * 60 -> {
                val hours = (minutes + 30) / 60
                "$hours h"
            }
            else -> Words.day(lang, (minutes / (24 * 60)).toInt())
        }
    }

    private fun List<Int>.averageOrNull(): Double? = if (isEmpty()) null else average()
}
