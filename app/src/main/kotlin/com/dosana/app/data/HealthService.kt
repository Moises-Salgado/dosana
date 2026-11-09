package com.dosana.app.data

import android.content.Context
import android.net.Uri
import com.dosana.app.data.db.AppDatabase
import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.Severity
import com.dosana.app.data.db.SideEffect
import com.dosana.app.data.prefs.SettingsRepository
import com.dosana.app.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Síntomas (con seguimiento), registro diario y mediciones. */
class HealthService(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val reminders: ReminderScheduler,
    private val clock: () -> Clock,
) {
    private val effects = db.sideEffectDao()
    private val checkIns = db.checkInDao()
    private val measurements = db.measurementDao()

    fun observeEffects(profileId: Long): Flow<List<SideEffect>> = effects.observeForProfile(profileId)

    fun observeCheckIns(profileId: Long, from: LocalDate, to: LocalDate): Flow<List<CheckIn>> = checkIns.observeRange(profileId, from, to)

    fun observeMeasurements(profileId: Long): Flow<List<Measurement>> = measurements.observeForProfile(profileId)

    /**
     * Guarda un síntoma. Si es moderado o severo, no tiene término y el seguimiento está activo,
     * programa la pregunta "¿sigue?" a las [FOLLOW_UP_HOURS] horas.
     */
    suspend fun saveEffect(effect: SideEffect): Long {
        val severity = effect.intensity?.let(Severity::fromIntensity) ?: effect.severity
        val wantsFollowUp =
            effect.endedAt == null && severity != Severity.MILD && settings.current().symptomFollowUp &&
                Duration.between(effect.occurredAt, Instant.now(clock())) < Duration.ofHours(FOLLOW_UP_STOP_HOURS)
        val followUp = if (wantsFollowUp) maxOf(effect.occurredAt, Instant.now(clock())).plus(Duration.ofHours(FOLLOW_UP_HOURS)) else null
        val toSave = effect.copy(severity = severity, followUpAt = if (effect.id == 0L) followUp else effect.followUpAt)
        val id =
            if (effect.id == 0L) {
                effects.insert(toSave)
            } else {
                effects.update(toSave)
                effect.id
            }
        reminders.reconcile()
        return id
    }

    suspend fun deleteEffect(id: Long) {
        effects.getById(id)?.photoFile?.let { photoFile(it).delete() }
        effects.delete(id)
        reminders.reconcile()
    }

    /** "Ya pasó": cierra el episodio ahora. */
    suspend fun endEffect(id: Long, at: Instant = Instant.now(clock())) {
        effects.setEnded(id, at)
        reminders.reconcile()
    }

    /** "Sigue": vuelve a preguntar más tarde, salvo que el episodio ya lleve un día abierto. */
    suspend fun stillOngoing(id: Long) {
        val effect = effects.getById(id) ?: return
        val now = Instant.now(clock())
        val next = now.plus(Duration.ofHours(FOLLOW_UP_HOURS))
        val keepAsking = Duration.between(effect.occurredAt, next) < Duration.ofHours(FOLLOW_UP_STOP_HOURS)
        effects.setFollowUp(id, if (keepAsking) next else null)
        reminders.reconcile()
    }

    /** Seguimientos vencidos: se notifican y se limpian (la respuesta los reprograma). */
    suspend fun takeDueFollowUps(): List<SideEffect> {
        val now = Instant.now(clock())
        val due = effects.getPendingFollowUps().filter { !it.followUpAt!!.isAfter(now) }
        due.forEach { effects.setFollowUp(it.id, null) }
        return due
    }

    suspend fun saveCheckIn(checkIn: CheckIn) = checkIns.upsert(checkIn.copy(updatedAt = Instant.now(clock())))

    suspend fun addMeasurement(measurement: Measurement): Long = measurements.insert(measurement)

    suspend fun deleteMeasurement(id: Long) = measurements.delete(id)

    /** Copia una foto elegida por el usuario al almacenamiento interno y devuelve su nombre de archivo. */
    suspend fun importPhoto(uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val name = "symptom_${UUID.randomUUID()}.jpg"
                context.contentResolver.openInputStream(uri)?.use { input ->
                    photoFile(name).outputStream().use { input.copyTo(it) }
                } ?: return@runCatching null
                name
            }.getOrNull()
        }

    fun photoFile(name: String): File = File(File(context.filesDir, "photos").apply { mkdirs() }, name)

    companion object {
        const val FOLLOW_UP_HOURS = 3L

        /** No se sigue preguntando por un episodio que lleva más de un día abierto. */
        const val FOLLOW_UP_STOP_HOURS = 24L
    }
}
