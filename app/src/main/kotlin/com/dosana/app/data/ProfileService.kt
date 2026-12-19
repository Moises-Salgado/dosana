package com.dosana.app.data

import androidx.room.withTransaction
import com.dosana.app.data.db.AppDatabase
import com.dosana.app.data.db.Profile
import com.dosana.app.data.prefs.SettingsRepository
import com.dosana.app.domain.PatientProfile
import com.dosana.app.notifications.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant

/** Perfiles del modo cuidador: cada uno tiene sus medicamentos, síntomas, diario y mediciones. */
class ProfileService(
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val reminders: ReminderScheduler,
) {
    private val profiles = db.profileDao()

    fun observeProfiles(): Flow<List<Profile>> = profiles.observeAll()

    /** Perfil activo (o el primero, si el guardado ya no existe). */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeActive(): Flow<Profile?> =
        combine(profiles.observeAll(), settings.activeProfileId) { all, id -> all.firstOrNull { it.id == id } ?: all.firstOrNull() }

    suspend fun active(): Profile? {
        val id = settings.current().activeProfileId
        return profiles.getById(id) ?: profiles.getAll().firstOrNull()
    }

    suspend fun count(): Int = profiles.getAll().size

    suspend fun switchTo(id: Long) = settings.setActiveProfile(id)

    suspend fun create(name: String, colorIndex: Int): Long {
        val id = profiles.insert(Profile(name = name.trim(), colorIndex = colorIndex, createdAt = Instant.now()))
        settings.setActiveProfile(id)
        return id
    }

    suspend fun update(profile: Profile) = profiles.update(profile.copy(name = profile.name.trim()))

    /** Borra el perfil con todos sus datos. Siempre queda al menos un perfil. */
    suspend fun delete(id: Long) {
        if (profiles.getAll().size <= 1) return
        db.withTransaction {
            db.medicationDao().deleteForProfile(id)
            db.sideEffectDao().deleteForProfile(id)
            db.checkInDao().deleteForProfile(id)
            db.measurementDao().deleteForProfile(id)
            db.planDao().deleteForProfile(id)
            profiles.delete(id)
        }
        if (settings.current().activeProfileId == id) {
            profiles.getAll().firstOrNull()?.let { settings.setActiveProfile(it.id) }
        }
        reminders.reconcile()
    }

    /**
     * Al iniciar: garantiza que exista un perfil y traslada los datos del paciente que
     * versiones anteriores guardaban en las preferencias.
     */
    suspend fun ensureReady() {
        if (profiles.getAll().isEmpty()) profiles.insert(Profile(id = AppDatabase.DEFAULT_PROFILE_ID))
        val legacy = settings.takeLegacyProfile() ?: return
        val target = profiles.getById(AppDatabase.DEFAULT_PROFILE_ID) ?: profiles.getAll().first()
        profiles.update(
            target.copy(
                name = target.name.ifBlank { legacy.name },
                birthDate = target.birthDate ?: legacy.birthDate,
                conditions = target.conditions.ifBlank { legacy.conditions },
                allergies = target.allergies.ifBlank { legacy.allergies },
                doctorName = target.doctorName.ifBlank { legacy.doctorName },
                doctorEmail = target.doctorEmail.ifBlank { legacy.doctorEmail },
                doctorPhone = target.doctorPhone.ifBlank { legacy.doctorPhone },
            ),
        )
    }
}

fun Profile.toPatient(): PatientProfile =
    PatientProfile(
        name = name,
        birthDate = birthDate,
        conditions = conditions,
        allergies = allergies,
        doctorName = doctorName,
        doctorEmail = doctorEmail,
        doctorPhone = doctorPhone,
    )
