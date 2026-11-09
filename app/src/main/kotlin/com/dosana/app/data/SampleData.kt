package com.dosana.app.data

import com.dosana.app.data.db.AppDatabase
import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.MeasureContext
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.PillIcon
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.data.db.Severity
import com.dosana.app.data.db.SideEffect
import com.dosana.app.domain.Schedule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.sin

/**
 * Datos de ejemplo para probar la app (solo se ofrece en builds de depuración).
 * Se cargan en el perfil activo. Precios y stocks son ilustrativos.
 */
object SampleData {
    suspend fun load(db: AppDatabase, profileId: Long, zone: ZoneId = ZoneId.systemDefault()) {
        val now = LocalDateTime.now(zone)
        val today = now.toLocalDate()
        val start = today.minusDays(27)
        val created = start.atStartOfDay(zone).toInstant()
        val meds =
            listOf(
                Medication(
                    name = "Metformina", strength = "850 mg", form = MedForm.TABLET, icon = PillIcon.TABLET_SCORED,
                    doseAmount = 1.0, times = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), instructions = "Con comida",
                    startDate = start, stock = 34.0, unitsPerBox = 30, boxPrice = 3990_00, colorIndex = 0, createdAt = created,
                    profileId = profileId,
                ),
                Medication(
                    name = "Losartán", strength = "50 mg", form = MedForm.TABLET, doseAmount = 1.0,
                    times = listOf(LocalTime.of(8, 0)), instructions = "En ayunas", startDate = start, stock = 5.0,
                    unitsPerBox = 30, boxPrice = 4590_00, colorIndex = 1, createdAt = created, profileId = profileId,
                ),
                Medication(
                    name = "Atorvastatina", strength = "20 mg", form = MedForm.TABLET, icon = PillIcon.TABLET_OVAL,
                    doseAmount = 1.0, times = listOf(LocalTime.of(21, 30)), instructions = "Antes de dormir",
                    startDate = start, stock = 22.0, unitsPerBox = 30, boxPrice = 6990_00, colorIndex = 2, createdAt = created,
                    profileId = profileId,
                ),
                Medication(
                    name = "Omeprazol", strength = "20 mg", form = MedForm.CAPSULE, doseAmount = 1.0,
                    times = listOf(LocalTime.of(7, 30)), instructions = "En ayunas", startDate = start, stock = 12.0,
                    unitsPerBox = 14, boxPrice = 2490_00, colorIndex = 4, createdAt = created, profileId = profileId,
                ),
                Medication(
                    name = "Vitamina D", strength = "100.000 UI", form = MedForm.DROPS, icon = PillIcon.VITAMIN,
                    doseAmount = 1.0, times = listOf(LocalTime.of(9, 0)), scheduleType = ScheduleType.EVERY_N_DAYS,
                    intervalDays = 7, startDate = start, stock = 3.0, colorIndex = 5, createdAt = created, profileId = profileId,
                ),
                Medication(
                    name = "Paracetamol", strength = "500 mg", form = MedForm.TABLET, doseAmount = 2.0,
                    scheduleType = ScheduleType.AS_NEEDED, maxDailyDoses = 4, instructions = "Si hay dolor o fiebre",
                    startDate = start, stock = 16.0, unitsPerBox = 16, boxPrice = 1490_00, colorIndex = 7, createdAt = created,
                    profileId = profileId,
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
                            medicationId = dose.medication.id, date = dose.date, minuteOfDay = dose.minuteOfDay,
                            status = status, actionAt = at, amount = if (status == DoseStatus.TAKEN) dose.amount else 0.0,
                        ),
                    )
                }
            }
            date = date.plusDays(1)
        }
        // Tomas SOS de paracetamol.
        val paracetamol = saved[5]
        listOf(2L to 14, 9L to 19, 16L to 11).forEach { (daysAgo, hour) ->
            val day = today.minusDays(daysAgo)
            logs.upsert(
                DoseLog(
                    medicationId = paracetamol.id, date = day, minuteOfDay = hour * 60, status = DoseStatus.TAKEN,
                    actionAt = at(day, hour, 0, zone), amount = 2.0,
                ),
            )
        }

        val metformina = saved[0]
        val losartan = saved[1]
        val effects = db.sideEffectDao()
        listOf(
            SideEffect(
                medicationId = metformina.id, medicationName = "Metformina 850 mg", symptom = "Náuseas", severity = Severity.MODERATE,
                intensity = 5, notes = "Después de la cena", occurredAt = at(today.minusDays(3), 21, 10, zone),
                endedAt = at(today.minusDays(3), 22, 5, zone), relief = "Agua con limón", profileId = profileId,
            ),
            SideEffect(
                medicationId = losartan.id, medicationName = "Losartán 50 mg", symptom = "Mareos", severity = Severity.MILD,
                intensity = 3, notes = "Al levantarme rápido", occurredAt = at(today.minusDays(6), 9, 30, zone), profileId = profileId,
            ),
            SideEffect(
                medicationId = losartan.id, medicationName = "Losartán 50 mg", symptom = "Mareos", severity = Severity.MILD,
                intensity = 2, occurredAt = at(today.minusDays(13), 9, 15, zone), profileId = profileId,
            ),
            SideEffect(
                medicationId = losartan.id, medicationName = "Losartán 50 mg", symptom = "Mareos", severity = Severity.MODERATE,
                intensity = 4, occurredAt = at(today.minusDays(20), 8, 50, zone), bodyArea = "Cabeza", profileId = profileId,
            ),
            SideEffect(
                medicationId = metformina.id, medicationName = "Metformina 850 mg", symptom = "Dolor de estómago", severity = Severity.MILD,
                intensity = 3, occurredAt = at(today.minusDays(11), 13, 0, zone), bodyArea = "Abdomen", profileId = profileId,
            ),
        ).forEach { effects.insert(it) }

        // Mediciones y registro diario de las últimas semanas.
        val measurements = db.measurementDao()
        val checkIns = db.checkInDao()
        for (daysAgo in 0L..27L) {
            val day = today.minusDays(daysAgo)
            val wave = sin(daysAgo / 3.0)
            if (daysAgo % 2 == 0L) {
                measurements.insert(
                    Measurement(
                        profileId = profileId, type = MeasurementType.BLOOD_PRESSURE, value = 128 + wave * 8 + (daysAgo % 5),
                        value2 = 82 + wave * 5, context = MeasureContext.RESTING, takenAt = at(day, 8, 15, zone),
                    ),
                )
            }
            if (daysAgo % 3 == 0L) {
                measurements.insert(
                    Measurement(
                        profileId = profileId, type = MeasurementType.GLUCOSE, value = 108 + wave * 12,
                        context = MeasureContext.FASTING, takenAt = at(day, 7, 40, zone),
                    ),
                )
            }
            if (daysAgo % 7 == 0L) {
                measurements.insert(Measurement(profileId = profileId, type = MeasurementType.WEIGHT, value = 82.4 - daysAgo * 0.05, takenAt = at(day, 7, 30, zone)))
            }
            if (daysAgo % 4 != 3L) {
                checkIns.upsert(
                    CheckIn(
                        profileId = profileId, date = day, mood = (3 + wave).toInt().coerceIn(1, 5),
                        energy = (3 + wave * 1.5).toInt().coerceIn(1, 5), sleep = (4 - (daysAgo % 3)).toInt().coerceIn(1, 5),
                        pain = (2 - wave * 2).toInt().coerceIn(0, 10),
                    ),
                )
            }
        }
    }

    private fun at(date: LocalDate, hour: Int, minute: Int, zone: ZoneId): Instant =
        date.atTime(hour, minute).atZone(zone).toInstant()
}
