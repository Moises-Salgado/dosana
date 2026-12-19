package com.dosana.app.domain

import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.TaperStep
import com.dosana.app.data.db.TreatmentPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PlanProgressTest {
    private val start = LocalDate.of(2026, 12, 19)
    private val plan = TreatmentPlan(id = 1, profileId = 1, name = "Rinitis", startDate = start)

    private fun med(
        id: Long,
        name: String,
        days: Long?,
        dose: Double = 1.0,
        taper: List<TaperStep> = emptyList(),
        from: LocalDate = start,
        active: Boolean = true,
    ) = Medication(
        id = id,
        name = name,
        form = MedForm.TABLET,
        doseAmount = dose,
        times = listOf(LocalTime.of(15, 0)),
        startDate = from,
        endDate = days?.let { from.plusDays(it - 1) },
        taperSteps = taper,
        active = active,
        planId = 1,
    )

    // Receta de ejemplo: prednisona 3-2-1 por 9 días y omeprazol por 10 días.
    private val prednisone =
        med(2, "Bersen", 9, dose = 3.0, taper = listOf(TaperStep(start.plusDays(3), 2.0), TaperStep(start.plusDays(6), 1.0)))
    private val omeprazole = med(3, "Omeprazol", 10)

    @Test
    fun finiteTreatmentEndsWithItsLongestMedication() {
        val p = PlanCalculator.progress(plan, listOf(prednisone, omeprazole), start.plusDays(4))
        assertEquals(5, p.day)
        assertEquals(10, p.totalDays)
        assertEquals(start.plusDays(9), p.endDate)
        assertEquals(0.5f, p.fraction!!, 0.001f)
        assertFalse(p.finished)
    }

    @Test
    fun taperShowsCurrentAndNextDose() {
        val m = PlanCalculator.med(prednisone, start.plusDays(4))
        assertEquals(PlanMedState.ONGOING, m.state)
        assertEquals(5, m.daysLeft)
        assertEquals(2.0, m.currentAmount, 0.0)
        assertEquals(TaperStep(start.plusDays(6), 1.0), m.nextStep)
        assertNull(PlanCalculator.med(prednisone, start.plusDays(7)).nextStep)
    }

    @Test
    fun permanentUseHasNoEnd() {
        val nasal = med(1, "Rino-val", null)
        val p = PlanCalculator.progress(plan, listOf(nasal, omeprazole), start.plusDays(20))
        assertNull(p.totalDays)
        assertNull(p.fraction)
        assertTrue(p.hasPermanent)
        assertEquals(21, p.day)
        assertEquals(PlanMedState.PERMANENT, p.meds.first().state)
        assertEquals(PlanMedState.FINISHED, p.meds.last().state)
    }

    @Test
    fun finishedAndUpcomingStates() {
        val later = med(4, "Reax", 84, from = start.plusDays(2))
        val p = PlanCalculator.progress(plan, listOf(omeprazole, later), start)
        assertEquals(1, p.day)
        assertEquals(86, p.totalDays)
        assertEquals(2, p.meds.first { it.medication.id == 4L }.startsIn)
        assertTrue(PlanCalculator.progress(plan, listOf(omeprazole), start.plusDays(10)).finished)
    }

    @Test
    fun pausedMedicationDoesNotExtendTheTreatment() {
        val paused = med(5, "Pausado", null, active = false)
        val p = PlanCalculator.progress(plan, listOf(omeprazole, paused), start)
        assertEquals(10, p.totalDays)
        assertEquals(PlanMedState.PAUSED, p.meds.last().state)
    }

    @Test
    fun emptyTreatmentHasNoEnd() {
        val p = PlanCalculator.progress(plan, emptyList(), start.minusDays(1))
        assertEquals(0, p.day)
        assertNull(p.totalDays)
        assertFalse(p.finished)
    }
}
