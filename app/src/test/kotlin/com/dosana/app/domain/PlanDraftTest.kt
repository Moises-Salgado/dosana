package com.dosana.app.domain

import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.TaperStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class PlanDraftTest {
    @Before
    fun spanish() {
        Locale.setDefault(Locale.forLanguageTag("es-CL"))
    }

    private val start = LocalDate.of(2026, 12, 19)

    @Test
    fun taperBecomesStepsAndEndDate() {
        // Bersen: 3 comprimidos por 3 días, luego 2 por 3 días, luego 1 por 3 días, a las 15:00.
        val draft =
            MedDraft(
                name = "Bersen",
                strength = "20 mg",
                times = listOf(LocalTime.of(15, 0)),
                tapering = true,
                stages = listOf(DoseStage(3.0, 3), DoseStage(2.0, 3), DoseStage(1.0, 3)),
                startDate = start,
            )
        val med = draft.toMedication(profileId = 1, planId = 7, colorIndex = 2)
        assertEquals(3.0, med.doseAmount, 0.0)
        assertEquals(listOf(TaperStep(start.plusDays(3), 2.0), TaperStep(start.plusDays(6), 1.0)), med.taperSteps)
        assertEquals(LocalDate.of(2026, 12, 27), med.endDate)
        assertEquals(7L, med.planId)
        assertEquals(draft.stages, PlanDrafts.stagesOf(med))
        assertEquals(
            "3 comprimidos por 3 días, luego 2 por 3 días, luego 1 por 3 días, a las 15:00. Termina el 27 dic.",
            PlanDrafts.summary(med),
        )
        // Ida y vuelta: el borrador se reconstruye igual al editar.
        val back = MedDraft.from(med)
        assertTrue(back.tapering)
        assertEquals(draft.stages, back.stages)
    }

    @Test
    fun simpleDurationAndPermanent() {
        val omeprazole = MedDraft(name = "Omeprazol", form = MedForm.CAPSULE, durationDays = 10, startDate = start)
        assertEquals(LocalDate.of(2026, 12, 28), omeprazole.endDate)
        val nasal =
            MedDraft(
                name = "Rino-val",
                form = MedForm.INHALER,
                amount = 2.0,
                times = PlanDrafts.timesFrom(LocalTime.of(8, 0), 2),
                durationDays = null,
                instructions = "en cada fosa nasal",
                startDate = start,
            )
        val med = nasal.toMedication(1, null, 0)
        assertNull(med.endDate)
        assertTrue(med.taperSteps.isEmpty())
        assertEquals("2 puffs, a las 08:00 y 20:00 (en cada fosa nasal). Sin fecha de término.", PlanDrafts.summary(med))
    }

    @Test
    fun timesSpreadFromFirst() {
        assertEquals(listOf(LocalTime.of(3, 0), LocalTime.of(15, 0)), PlanDrafts.timesFrom(LocalTime.of(15, 0), 2))
        assertEquals(listOf(LocalTime.of(0, 0), LocalTime.of(8, 0), LocalTime.of(16, 0)), PlanDrafts.timesFrom(LocalTime.of(8, 0), 3))
    }

    @Test
    fun stepDownFillsStages() {
        assertEquals(listOf(DoseStage(3.0, 3), DoseStage(2.0, 3), DoseStage(1.0, 3)), PlanDrafts.stepDown(3.0, 3))
    }

    @Test
    fun validation() {
        assertFalse(MedDraft(startDate = start).isValid)
        assertTrue(MedDraft(name = "X", startDate = start).isValid)
        assertFalse(MedDraft(name = "X", tapering = true, startDate = start).isValid)
    }
}
