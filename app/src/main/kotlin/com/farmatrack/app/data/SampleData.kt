package com.farmatrack.app.data

import com.farmatrack.app.data.db.AppDatabase
import com.farmatrack.app.data.db.DoseLog
import com.farmatrack.app.data.db.DoseStatus
import com.farmatrack.app.data.db.MedForm
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.data.db.Severity
import com.farmatrack.app.data.db.SideEffect
import com.farmatrack.app.domain.Schedule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Datos de ejemplo para probar la app (solo se ofrece en builds de depuración).
 * Precios y stocks son ilustrativos.
 */
object SampleData {
    suspend fun load(db: AppDatabase, treatment: TreatmentService, zone: ZoneId = ZoneId.systemDefault()) {
        val now = LocalDateTime.now(zone)
        val today = now.toLocalDate()
        val start = today.minusDays(27)
        val created = start.atStartOfDay(zone).toInstant()
        val meds =
            listOf(
                Medication(
                    name = "Metformina",
                    strength = "850 mg",
                    form = MedForm.TABLET,
                    doseAmount = 1.0,
                    times = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
                    instructions = "Con comida",
                    startDate = start,
                    stock = 34.0,
                    unitsPerBox = 30,
                    boxPrice = 3990_00,
                    colorIndex = 0,
                    createdAt = created,
                ),
                Medication(
                    name = "Losartán",
                    strength = "50 mg",
                    form = MedForm.TABLET,
                    doseAmount = 1.0,
                    times = listOf(LocalTime.of(8, 0)),
                    instructions = "En ayunas",
                    startDate = start,
                    stock = 5.0,
                    unitsPerBox = 30,
                    boxPrice = 4590_00,
                    colorIndex = 1,
                    createdAt = created,
                ),
                Medication(
                    name = "Atorvastatina",
                    strength = "20 mg",
                    form = MedForm.TABLET,
                    doseAmount = 1.0,
                    times = listOf(LocalTime.of(21, 30)),
                    instructions = "Antes de dormir",
                    startDate = start,
                    stock = 22.0,
                    unitsPerBox = 30,
                    boxPrice = 6990_00,
                    colorIndex = 2,
                    createdAt = created,
                ),
                Medication(
                    name = "Omeprazol",
                    strength = "20 mg",
                    form = MedForm.CAPSULE,
                    doseAmount = 1.0,
                    times = listOf(LocalTime.of(7, 30)),
                    instructions = "En ayunas",
                    startDate = start,
                    stock = 12.0,
                    unitsPerBox = 14,
                    boxPrice = 2490_00,
                    colorIndex = 4,
                    createdAt = created,
                ),
            )
        val saved = meds.map { it.copy(id = db.medicationDao().insert(it)) }

        // Historial: la mayoría de las tomas registradas, algunas omitidas u olvidadas.
        val logs = db.doseLogDao()
        var date: LocalDate = start
        var counter = 0
        while (!date.isAfter(today)) {
            Schedule.dosesOn(saved, date).forEach { dose ->
                if (dose.dateTime.isAfter(now)) return@forEach
                counter++
                val status =
                    when {
                        counter % 17 == 0 -> null
                        counter % 23 == 0 -> DoseStatus.SKIPPED
                        else -> DoseStatus.TAKEN
                    }
                if (status != null) {
                    val at = dose.dateTime.plusMinutes((counter % 4) * 7L).atZone(zone).toInstant()
                    logs.upsert(
                        DoseLog(
                            medicationId = dose.medication.id,
                            date = dose.date,
                            minuteOfDay = dose.minuteOfDay,
                            status = status,
                            actionAt = at,
                            amount = if (status == DoseStatus.TAKEN) dose.medication.doseAmount else 0.0,
                        ),
                    )
                }
            }
            date = date.plusDays(1)
        }

        val metformina = saved[0]
        val losartan = saved[1]
        treatment.addSideEffect(
            SideEffect(
                medicationId = metformina.id,
                medicationName = "Metformina 850 mg",
                symptom = "Náuseas",
                severity = Severity.MODERATE,
                notes = "Después de la cena, duró cerca de una hora",
                occurredAt = at(today.minusDays(3), 21, 10, zone),
            ),
        )
        treatment.addSideEffect(
            SideEffect(
                medicationId = losartan.id,
                medicationName = "Losartán 50 mg",
                symptom = "Mareos",
                severity = Severity.MILD,
                notes = "Al levantarme rápido",
                occurredAt = at(today.minusDays(6), 9, 30, zone),
            ),
        )
        treatment.addSideEffect(
            SideEffect(
                medicationId = metformina.id,
                medicationName = "Metformina 850 mg",
                symptom = "Dolor de estómago",
                severity = Severity.MILD,
                occurredAt = at(today.minusDays(11), 13, 0, zone),
            ),
        )
    }

    private fun at(date: LocalDate, hour: Int, minute: Int, zone: ZoneId): Instant =
        date.atTime(hour, minute).atZone(zone).toInstant()
}
