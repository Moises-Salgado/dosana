package com.dosana.app.domain

import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.data.db.TaperStep
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Tramo de una dosis que va bajando: [amount] por toma durante [days] días. */
data class DoseStage(val amount: Double, val days: Int)

/**
 * Remedio tal como se copia de la receta en el asistente de Tratamientos: pocas preguntas,
 * en el orden en que se lee la receta. [toMedication] lo convierte al modelo completo.
 */
data class MedDraft(
    val name: String = "",
    val strength: String = "",
    val form: MedForm = MedForm.TABLET,
    /** Cantidad por toma cuando no cambia con los días. */
    val amount: Double = 1.0,
    val times: List<LocalTime> = PlanDrafts.defaultTimes(1),
    /** Días de tratamiento; null = sin fecha de término. Se ignora si [tapering]. */
    val durationDays: Int? = 7,
    /** "¿La cantidad cambia con los días?" */
    val tapering: Boolean = false,
    val stages: List<DoseStage> = emptyList(),
    val instructions: String = "",
    val startDate: LocalDate,
) {
    val isValid: Boolean
        get() = name.isNotBlank() && times.isNotEmpty() && (if (tapering) stages.isNotEmpty() && stages.all { it.amount > 0 && it.days > 0 } else amount > 0)

    val timesPerDay: Int get() = times.size

    /** Último día de toma; null si no tiene término. */
    val endDate: LocalDate?
        get() =
            if (tapering && stages.isNotEmpty()) {
                startDate.plusDays(stages.sumOf { it.days }.toLong() - 1)
            } else {
                durationDays?.let { startDate.plusDays(it.toLong() - 1) }
            }

    /** Medicamento completo, sin stock ni precio (se agregan después en Pastillas si se quiere). */
    fun toMedication(
        profileId: Long,
        planId: Long?,
        colorIndex: Int,
        base: Medication? = null,
    ): Medication {
        val steps =
            if (tapering && stages.size > 1) {
                var from = startDate
                stages.zipWithNext().map { (current, next) ->
                    from = from.plusDays(current.days.toLong())
                    TaperStep(from, next.amount)
                }
            } else {
                emptyList()
            }
        val template = base ?: Medication(name = "", startDate = startDate, colorIndex = colorIndex)
        return template.copy(
            name = name.trim(),
            strength = strength.trim(),
            form = form,
            doseAmount = if (tapering) stages.firstOrNull()?.amount ?: amount else amount,
            times = times.distinct().sorted(),
            instructions = instructions.trim(),
            startDate = startDate,
            endDate = endDate,
            profileId = profileId,
            planId = planId,
            scheduleType = ScheduleType.DAILY,
            daysMask = com.dosana.app.data.db.Days.ALL,
            timeDoses = emptyMap(),
            taperSteps = steps,
            maxDailyDoses = null,
            active = true,
        )
    }

    companion object {
        /** Borrador para editar un medicamento diario ya guardado. */
        fun from(med: Medication): MedDraft {
            val stages = PlanDrafts.stagesOf(med)
            return MedDraft(
                name = med.name,
                strength = med.strength,
                form = med.form,
                amount = med.doseAmount,
                times = med.times.sorted().ifEmpty { PlanDrafts.defaultTimes(1) },
                durationDays = med.endDate?.let { ChronoUnit.DAYS.between(med.startDate, it).toInt() + 1 },
                tapering = med.taperSteps.isNotEmpty() && med.endDate != null,
                stages = if (med.taperSteps.isNotEmpty() && med.endDate != null) stages else emptyList(),
                instructions = med.instructions,
                startDate = med.startDate,
            )
        }
    }
}

object PlanDrafts {
    /** Duraciones que se ofrecen como botones (días); null = sin fecha de término. */
    val durations: List<Int?> = listOf(3, 5, 7, 10, 14, 30, 90, null)

    /** Horarios habituales según las veces al día: 1 → 8:00; 2 → 8 y 20; 3 → 8, 16 y 0; 4 → 6, 12, 18 y 0. */
    fun defaultTimes(perDay: Int): List<LocalTime> =
        when (perDay) {
            1 -> listOf(LocalTime.of(8, 0))
            2 -> listOf(LocalTime.of(8, 0), LocalTime.of(20, 0))
            3 -> listOf(LocalTime.of(0, 0), LocalTime.of(8, 0), LocalTime.of(16, 0))
            else -> listOf(LocalTime.of(0, 0), LocalTime.of(6, 0), LocalTime.of(12, 0), LocalTime.of(18, 0))
        }

    /**
     * Cambia las veces al día conservando la primera hora elegida: el resto se reparte
     * cada 24/n horas desde ella (p. ej. 15:00 y 2 veces → 15:00 y 03:00).
     */
    fun timesFrom(first: LocalTime, perDay: Int): List<LocalTime> {
        val n = perDay.coerceIn(1, 4)
        val step = 24L * 60 / n
        return (0 until n).map { first.plusMinutes(step * it) }.sorted()
    }

    /** Atajo "bajar de a 1 cada [days] días" desde [from] hasta 1 (p. ej. 3 → 3, 2, 1). */
    fun stepDown(from: Double, days: Int, by: Double = 1.0): List<DoseStage> {
        val stages = mutableListOf<DoseStage>()
        var amount = from
        while (amount > 0.001 && stages.size < 20) {
            stages += DoseStage(Math.round(amount * 100) / 100.0, days.coerceAtLeast(1))
            amount -= by
        }
        return stages
    }

    /** Tramos de un medicamento con dosis escalonada (el último llega hasta su término). */
    fun stagesOf(med: Medication): List<DoseStage> {
        val end = med.endDate ?: return emptyList()
        val bounds = med.taperSteps.filter { it.from.isAfter(med.startDate) && !it.from.isAfter(end) }
        val starts = listOf(med.startDate to med.doseAmount) + bounds.map { it.from to it.amount }
        return starts.mapIndexed { i, (from, amount) ->
            val until = if (i + 1 < starts.size) starts[i + 1].first.minusDays(1) else end
            DoseStage(amount, ChronoUnit.DAYS.between(from, until).toInt() + 1)
        }
    }

    /** Nombre por defecto de un tratamiento nuevo: "Receta del 19 dic". */
    fun defaultName(date: LocalDate, lang: Lang = Lang.current()): String =
        tr(lang, "Receta del ${Dates.short(date)}", "Prescription of ${Dates.short(date)}", "Receita de ${Dates.short(date)}")

    /** "08:00 y 20:00" */
    fun timesText(times: List<LocalTime>, lang: Lang = Lang.current()): String {
        val parts = times.sorted().map(Dates::time)
        return if (parts.size <= 1) parts.joinToString() else parts.dropLast(1).joinToString(", ") + Words.and(lang) + parts.last()
    }

    /**
     * Resumen en una frase, como lo diría una persona:
     * "3 comprimidos por 3 días, luego 2 por 3 días, luego 1 por 3 días, a las 15:00. Termina el 27 dic."
     */
    fun summary(med: Medication, lang: Lang = Lang.current()): String {
        val stages = if (med.taperSteps.isNotEmpty()) stagesOf(med) else emptyList()
        val at = tr(lang, "a las", "at", "às")
        val dose =
            if (stages.size > 1) {
                stages.mapIndexed { i, s ->
                    val qty = if (i == 0) Quantities.withUnit(s.amount, med.form, lang) else Quantities.format(s.amount, lang)
                    val days = Words.day(lang, s.days)
                    if (i == 0) tr(lang, "$qty por $days", "$qty for $days", "$qty por $days") else tr(lang, "luego $qty por $days", "then $qty for $days", "depois $qty por $days")
                }.joinToString(", ")
            } else {
                Quantities.withUnit(med.doseAmount, med.form, lang)
            }
        val times = if (med.times.isEmpty()) Words.asNeeded(lang) else "$at ${timesText(med.times, lang)}"
        val note = med.instructions.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val end =
            med.endDate?.let { tr(lang, "Termina el ${Dates.short(it)}.", "Ends ${Dates.short(it)}.", "Termina em ${Dates.short(it)}.") }
                ?: tr(lang, "Sin fecha de término.", "No end date.", "Sem data de término.")
        return "$dose, $times$note. $end"
    }
}
