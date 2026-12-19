package com.dosana.app.domain

import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.TaperStep
import com.dosana.app.data.db.TreatmentPlan
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** En qué punto está un medicamento dentro de su tratamiento. */
enum class PlanMedState {
    /** Empieza más adelante. */
    UPCOMING,

    /** En curso, con fecha de término. */
    ONGOING,

    /** En curso sin fecha de término (uso permanente). */
    PERMANENT,

    /** Ya terminó. */
    FINISHED,

    /** Suspendido a mano. */
    PAUSED,
}

data class PlanMedProgress(
    val medication: Medication,
    val state: PlanMedState,
    /** Días que quedan contando hoy (solo ONGOING). */
    val daysLeft: Int? = null,
    /** Días hasta que empieza (solo UPCOMING). */
    val startsIn: Int? = null,
    /** Dosis por toma vigente hoy. */
    val currentAmount: Double,
    /** Próximo cambio de dosis escalonada, si queda alguno. */
    val nextStep: TaperStep? = null,
)

data class PlanProgress(
    val plan: TreatmentPlan,
    /** Día del tratamiento (1 = primer día); 0 si aún no empieza. */
    val day: Int,
    /** Duración total en días; null si algún medicamento es de uso permanente o no hay medicamentos. */
    val totalDays: Int?,
    /** Último día del tratamiento; null en los mismos casos que [totalDays]. */
    val endDate: LocalDate?,
    val finished: Boolean,
    val meds: List<PlanMedProgress>,
) {
    /** Avance de 0 a 1; null si no tiene término. */
    val fraction: Float? get() = totalDays?.let { (day.toFloat() / it).coerceIn(0f, 1f) }

    val hasPermanent: Boolean get() = meds.any { it.state == PlanMedState.PERMANENT }
}

object PlanCalculator {
    fun progress(plan: TreatmentPlan, medications: List<Medication>, today: LocalDate): PlanProgress {
        val meds =
            medications.map { med(it, today) }
                .sortedWith(compareBy({ stateOrder(it.state) }, { it.daysLeft ?: it.startsIn ?: Int.MAX_VALUE }, { it.medication.name.lowercase() }))
        // Los suspendidos no alargan el tratamiento.
        val counted = medications.filter { it.active }
        val start = (counted.map { it.startDate } + plan.startDate).min()
        val end = if (counted.isEmpty() || counted.any { it.endDate == null }) null else counted.mapNotNull { it.endDate }.max()
        val day = if (today.isBefore(start)) 0 else ChronoUnit.DAYS.between(start, today).toInt() + 1
        val total = end?.let { ChronoUnit.DAYS.between(start, it).toInt() + 1 }?.coerceAtLeast(1)
        return PlanProgress(
            plan = plan,
            day = day,
            totalDays = total,
            endDate = end,
            finished = end != null && today.isAfter(end),
            meds = meds,
        )
    }

    fun med(medication: Medication, today: LocalDate): PlanMedProgress {
        val end = medication.endDate
        val state =
            when {
                !medication.active -> PlanMedState.PAUSED
                end != null && today.isAfter(end) -> PlanMedState.FINISHED
                today.isBefore(medication.startDate) -> PlanMedState.UPCOMING
                end == null -> PlanMedState.PERMANENT
                else -> PlanMedState.ONGOING
            }
        return PlanMedProgress(
            medication = medication,
            state = state,
            daysLeft = if (state == PlanMedState.ONGOING && end != null) ChronoUnit.DAYS.between(today, end).toInt() + 1 else null,
            startsIn = if (state == PlanMedState.UPCOMING) ChronoUnit.DAYS.between(today, medication.startDate).toInt() else null,
            currentAmount = Schedule.baseAmountOn(medication, today),
            nextStep = if (state == PlanMedState.FINISHED || state == PlanMedState.PAUSED) null else medication.taperSteps.firstOrNull { it.from.isAfter(today) },
        )
    }

    private fun stateOrder(state: PlanMedState) =
        when (state) {
            PlanMedState.ONGOING -> 0
            PlanMedState.PERMANENT -> 1
            PlanMedState.UPCOMING -> 2
            PlanMedState.PAUSED -> 3
            PlanMedState.FINISHED -> 4
        }
}
