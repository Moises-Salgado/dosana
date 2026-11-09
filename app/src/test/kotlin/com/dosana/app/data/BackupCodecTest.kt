package com.dosana.app.data

import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.Profile
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.data.db.Severity
import com.dosana.app.data.db.SideEffect
import com.dosana.app.data.db.TaperStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class BackupCodecTest {
    private val day = LocalDate.of(2026, 11, 2)

    private fun sample(): BackupFile {
        val med =
            Medication(
                id = 7, name = "Prednisona", strength = "20 mg", doseAmount = 2.0, times = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
                startDate = day, stock = 18.5, profileId = 2, scheduleType = ScheduleType.CYCLE, cycleOnDays = 5, cycleOffDays = 2,
                timeDoses = mapOf(LocalTime.of(20, 0) to 1.0), taperSteps = listOf(TaperStep(day.plusDays(7), 1.5)), createdAt = Instant.ofEpochMilli(1000),
            )
        return BackupMapper.toBackup(
            profiles = listOf(Profile(id = 2, name = "Mamá", birthDate = LocalDate.of(1950, 3, 4), createdAt = Instant.ofEpochMilli(5))),
            medications = listOf(med),
            logs = listOf(DoseLog(medicationId = 7, date = day, minuteOfDay = 480, status = DoseStatus.TAKEN, actionAt = Instant.ofEpochMilli(9), amount = 2.0)),
            effects = listOf(SideEffect(id = 3, medicationId = 7, medicationName = "Prednisona", symptom = "Insomnio", severity = Severity.MODERATE, intensity = 5, occurredAt = Instant.ofEpochMilli(10), profileId = 2)),
            checkIns = listOf(CheckIn(profileId = 2, date = day, mood = 4, pain = 1)),
            measurements = listOf(Measurement(profileId = 2, type = MeasurementType.BLOOD_PRESSURE, value = 130.0, value2 = 85.0, takenAt = Instant.ofEpochMilli(11))),
            activeProfileId = 2,
            exportedAt = 42,
        )
    }

    @Test
    fun plainBackupRoundTrip() {
        val bytes = BackupCodec.encode(sample(), null)
        assertTrue(bytes.toString(Charsets.UTF_8).contains("\"app\":\"dosana\""))
        val restored = BackupMapper.fromBackup(BackupCodec.decode(bytes, null))
        val med = restored.medications.single()
        assertEquals(ScheduleType.CYCLE, med.scheduleType)
        assertEquals(1.0, med.timeDoses[LocalTime.of(20, 0)]!!, 1e-9)
        assertEquals(1.5, med.taperSteps.single().amount, 1e-9)
        assertEquals(2L, med.profileId)
        assertEquals("Mamá", restored.profiles.single().name)
        assertEquals(1, restored.logs.size)
        assertEquals(5, restored.effects.single().intensity)
        assertEquals(85.0, restored.measurements.single().value2!!, 1e-9)
        assertEquals(4, restored.checkIns.single().mood)
    }

    @Test
    fun encryptedBackupNeedsTheRightPassword() {
        val bytes = BackupCodec.encode(sample(), "clave-secreta")
        assertFalse(bytes.toString(Charsets.ISO_8859_1).contains("Prednisona"))
        assertEquals("Mamá", BackupCodec.decode(bytes, "clave-secreta").profiles.single().name)
        assertEquals(BackupException.Reason.NEEDS_PASSWORD, runCatching { BackupCodec.decode(bytes, null) }.exceptionOrNull().let { (it as BackupException).reason })
        assertEquals(BackupException.Reason.WRONG_PASSWORD, runCatching { BackupCodec.decode(bytes, "otra") }.exceptionOrNull().let { (it as BackupException).reason })
        assertEquals(BackupException.Reason.NOT_A_BACKUP, runCatching { BackupCodec.decode("hola".toByteArray(), null) }.exceptionOrNull().let { (it as BackupException).reason })
    }

    @Test
    fun orphanReferencesAreRepaired() {
        val broken = sample().copy(profiles = emptyList())
        val restored = BackupMapper.fromBackup(broken)
        // Sin perfiles en el archivo se crea el perfil 1 y los datos pasan a él.
        assertEquals(1L, restored.profiles.single().id)
        assertEquals(1L, restored.medications.single().profileId)
        assertTrue(restored.checkIns.isEmpty())
    }
}
