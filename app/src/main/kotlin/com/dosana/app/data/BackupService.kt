package com.dosana.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.dosana.app.data.db.AppDatabase
import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.Converters
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.MeasureContext
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.PillIcon
import com.dosana.app.data.db.Profile
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.data.db.Severity
import com.dosana.app.data.db.SideEffect
import com.dosana.app.data.db.TreatmentPlan
import com.dosana.app.data.prefs.SettingsRepository
import com.dosana.app.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Error de respaldo con un motivo que la UI puede explicar. */
class BackupException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { WRONG_PASSWORD, NEEDS_PASSWORD, NOT_A_BACKUP, NEWER_VERSION, IO }
}

/** Exporta e importa todos los datos en un archivo; opcionalmente cifrado con contraseña. */
class BackupService(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val reminders: ReminderScheduler,
) {
    suspend fun export(uri: Uri, password: String?) =
        withContext(Dispatchers.IO) {
            val bytes = BackupCodec.encode(snapshot(), password)
            val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw BackupException(BackupException.Reason.IO)
            stream.use { it.write(bytes) }
            settings.setLastBackup(System.currentTimeMillis())
        }

    /** Reemplaza todos los datos por los del respaldo. */
    suspend fun import(uri: Uri, password: String?): BackupFile =
        withContext(Dispatchers.IO) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw BackupException(BackupException.Reason.IO)
            val backup = BackupCodec.decode(bytes, password)
            restore(backup)
            backup
        }

    private suspend fun snapshot(): BackupFile =
        BackupMapper.toBackup(
            profiles = db.profileDao().getAll(),
            medications = db.medicationDao().getAll(),
            logs = db.doseLogDao().getAll(),
            effects = db.sideEffectDao().getAll(),
            checkIns = db.checkInDao().getAll(),
            measurements = db.measurementDao().getAll(),
            plans = db.planDao().getAll(),
            activeProfileId = settings.current().activeProfileId,
        )

    private suspend fun restore(backup: BackupFile) {
        val data = BackupMapper.fromBackup(backup)
        db.withTransaction {
            db.measurementDao().deleteAll()
            db.planDao().deleteAll()
            db.checkInDao().deleteAll()
            db.sideEffectDao().deleteAll()
            db.medicationDao().deleteAll() // borra en cascada los registros de tomas
            db.profileDao().deleteAll()
            db.profileDao().insertAll(data.profiles)
            db.planDao().insertAll(data.plans)
            db.medicationDao().insertAll(data.medications)
            db.doseLogDao().insertAll(data.logs)
            db.sideEffectDao().insertAll(data.effects)
            db.checkInDao().insertAll(data.checkIns)
            db.measurementDao().insertAll(data.measurements)
        }
        val active = data.profiles.firstOrNull { it.id == backup.activeProfileId } ?: data.profiles.firstOrNull()
        active?.let { settings.setActiveProfile(it.id) }
        reminders.reconcile()
    }
}

// ---------- Formato del archivo (versionado; independiente del esquema de Room) ----------

@Serializable
data class BackupFile(
    val app: String = "dosana",
    val version: Int = BackupCodec.FORMAT_VERSION,
    val exportedAt: Long,
    val activeProfileId: Long = 1,
    val profiles: List<ProfileDto> = emptyList(),
    val medications: List<MedicationDto> = emptyList(),
    val logs: List<DoseLogDto> = emptyList(),
    val effects: List<EffectDto> = emptyList(),
    val checkIns: List<CheckInDto> = emptyList(),
    val measurements: List<MeasurementDto> = emptyList(),
    val plans: List<PlanDto> = emptyList(),
)

@Serializable
data class ProfileDto(
    val id: Long,
    val name: String,
    val colorIndex: Int = 0,
    val birthDate: Long? = null,
    val conditions: String = "",
    val allergies: String = "",
    val doctorName: String = "",
    val doctorEmail: String = "",
    val doctorPhone: String = "",
    val createdAt: Long = 0,
)

@Serializable
data class MedicationDto(
    val id: Long,
    val profileId: Long = 1,
    val name: String,
    val strength: String = "",
    val form: String = "TABLET",
    val doseAmount: Double = 1.0,
    val times: String = "",
    val daysMask: Int = 0b1111111,
    val instructions: String = "",
    val startDate: Long,
    val endDate: Long? = null,
    val stock: Double = 0.0,
    val unitsPerBox: Int? = null,
    val boxPrice: Long? = null,
    val lowStockDays: Int = 7,
    val colorIndex: Int = 0,
    val icon: String = "AUTO",
    val notes: String = "",
    val active: Boolean = true,
    val createdAt: Long = 0,
    val scheduleType: String = "DAILY",
    val intervalDays: Int = 2,
    val cycleOnDays: Int = 21,
    val cycleOffDays: Int = 7,
    val timeDoses: String = "",
    val taperSteps: String = "",
    val maxDailyDoses: Int? = null,
    val planId: Long? = null,
)

@Serializable
data class PlanDto(
    val id: Long,
    val profileId: Long = 1,
    val name: String,
    val doctorName: String = "",
    val startDate: Long,
    val notes: String = "",
    val createdAt: Long = 0,
)

@Serializable
data class DoseLogDto(
    val medicationId: Long,
    val date: Long,
    val minuteOfDay: Int,
    val status: String,
    val actionAt: Long,
    val amount: Double,
)

@Serializable
data class EffectDto(
    val id: Long,
    val profileId: Long = 1,
    val medicationId: Long? = null,
    val medicationName: String? = null,
    val symptom: String,
    val severity: String,
    val notes: String = "",
    val occurredAt: Long,
    val intensity: Int? = null,
    val endedAt: Long? = null,
    val bodyArea: String = "",
    val relief: String = "",
)

@Serializable
data class CheckInDto(
    val profileId: Long,
    val date: Long,
    val mood: Int? = null,
    val energy: Int? = null,
    val sleep: Int? = null,
    val pain: Int? = null,
    val note: String = "",
)

@Serializable
data class MeasurementDto(
    val profileId: Long,
    val type: String,
    val value: Double,
    val value2: Double? = null,
    val context: String = "NONE",
    val takenAt: Long,
    val note: String = "",
)

/** Datos listos para insertar en la base. */
data class RestoredData(
    val profiles: List<Profile>,
    val medications: List<Medication>,
    val logs: List<DoseLog>,
    val effects: List<SideEffect>,
    val checkIns: List<CheckIn>,
    val measurements: List<Measurement>,
    val plans: List<TreatmentPlan> = emptyList(),
)

object BackupMapper {
    private val converters = Converters()

    private inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback

    fun toBackup(
        profiles: List<Profile>,
        medications: List<Medication>,
        logs: List<DoseLog>,
        effects: List<SideEffect>,
        checkIns: List<CheckIn>,
        measurements: List<Measurement>,
        activeProfileId: Long,
        exportedAt: Long = System.currentTimeMillis(),
        plans: List<TreatmentPlan> = emptyList(),
    ) = BackupFile(
        exportedAt = exportedAt,
        activeProfileId = activeProfileId,
        profiles =
            profiles.map {
                ProfileDto(
                    it.id, it.name, it.colorIndex, it.birthDate?.toEpochDay(), it.conditions, it.allergies,
                    it.doctorName, it.doctorEmail, it.doctorPhone, it.createdAt.toEpochMilli(),
                )
            },
        medications =
            medications.map {
                MedicationDto(
                    id = it.id, profileId = it.profileId, name = it.name, strength = it.strength, form = it.form.name,
                    doseAmount = it.doseAmount, times = converters.timesToString(it.times), daysMask = it.daysMask,
                    instructions = it.instructions, startDate = it.startDate.toEpochDay(), endDate = it.endDate?.toEpochDay(),
                    stock = it.stock, unitsPerBox = it.unitsPerBox, boxPrice = it.boxPrice, lowStockDays = it.lowStockDays,
                    colorIndex = it.colorIndex, icon = it.icon.name, notes = it.notes, active = it.active,
                    createdAt = it.createdAt.toEpochMilli(), scheduleType = it.scheduleType.name, intervalDays = it.intervalDays,
                    cycleOnDays = it.cycleOnDays, cycleOffDays = it.cycleOffDays, timeDoses = converters.timeDosesToString(it.timeDoses),
                    taperSteps = converters.taperToString(it.taperSteps), maxDailyDoses = it.maxDailyDoses, planId = it.planId,
                )
            },
        logs = logs.map { DoseLogDto(it.medicationId, it.date.toEpochDay(), it.minuteOfDay, it.status.name, it.actionAt.toEpochMilli(), it.amount) },
        effects =
            effects.map {
                EffectDto(
                    it.id, it.profileId, it.medicationId, it.medicationName, it.symptom, it.severity.name, it.notes,
                    it.occurredAt.toEpochMilli(), it.intensity, it.endedAt?.toEpochMilli(), it.bodyArea, it.relief,
                )
            },
        checkIns = checkIns.map { CheckInDto(it.profileId, it.date.toEpochDay(), it.mood, it.energy, it.sleep, it.pain, it.note) },
        measurements = measurements.map { MeasurementDto(it.profileId, it.type.name, it.value, it.value2, it.context.name, it.takenAt.toEpochMilli(), it.note) },
        plans = plans.map { PlanDto(it.id, it.profileId, it.name, it.doctorName, it.startDate.toEpochDay(), it.notes, it.createdAt.toEpochMilli()) },
    )

    fun fromBackup(b: BackupFile): RestoredData {
        val profiles =
            b.profiles.map {
                Profile(
                    it.id, it.name, it.colorIndex, it.birthDate?.let(LocalDate::ofEpochDay), it.conditions, it.allergies,
                    it.doctorName, it.doctorEmail, it.doctorPhone, Instant.ofEpochMilli(it.createdAt),
                )
            }.ifEmpty { listOf(Profile(id = 1)) }
        val profileIds = profiles.map { it.id }.toSet()
        val fallbackProfile = profiles.first().id
        val plans =
            b.plans.filter { it.profileId in profileIds }.map {
                TreatmentPlan(
                    id = it.id, profileId = it.profileId, name = it.name, doctorName = it.doctorName,
                    startDate = LocalDate.ofEpochDay(it.startDate), notes = it.notes, createdAt = Instant.ofEpochMilli(it.createdAt),
                )
            }
        val planIds = plans.map { it.id }.toSet()
        val medications =
            b.medications.map {
                Medication(
                    id = it.id, name = it.name, strength = it.strength, form = enumOr(it.form, MedForm.OTHER),
                    doseAmount = it.doseAmount, times = converters.stringToTimes(it.times), daysMask = it.daysMask,
                    instructions = it.instructions, startDate = LocalDate.ofEpochDay(it.startDate), endDate = it.endDate?.let(LocalDate::ofEpochDay),
                    stock = it.stock, unitsPerBox = it.unitsPerBox, boxPrice = it.boxPrice, lowStockDays = it.lowStockDays,
                    colorIndex = it.colorIndex, icon = enumOr(it.icon, PillIcon.AUTO), notes = it.notes, active = it.active,
                    createdAt = Instant.ofEpochMilli(it.createdAt), profileId = if (it.profileId in profileIds) it.profileId else fallbackProfile,
                    scheduleType = enumOr(it.scheduleType, ScheduleType.DAILY), intervalDays = it.intervalDays,
                    cycleOnDays = it.cycleOnDays, cycleOffDays = it.cycleOffDays, timeDoses = converters.stringToTimeDoses(it.timeDoses),
                    taperSteps = converters.stringToTaper(it.taperSteps), maxDailyDoses = it.maxDailyDoses,
                    planId = it.planId?.takeIf { id -> id in planIds },
                )
            }
        val medIds = medications.map { it.id }.toSet()
        return RestoredData(
            plans = plans,
            profiles = profiles,
            medications = medications,
            logs =
                b.logs.filter { it.medicationId in medIds }.map {
                    DoseLog(
                        medicationId = it.medicationId, date = LocalDate.ofEpochDay(it.date), minuteOfDay = it.minuteOfDay,
                        status = enumOr(it.status, DoseStatus.TAKEN), actionAt = Instant.ofEpochMilli(it.actionAt), amount = it.amount,
                    )
                },
            effects =
                b.effects.map {
                    SideEffect(
                        id = it.id, medicationId = it.medicationId?.takeIf { id -> id in medIds }, medicationName = it.medicationName,
                        symptom = it.symptom, severity = enumOr(it.severity, Severity.MILD), notes = it.notes,
                        occurredAt = Instant.ofEpochMilli(it.occurredAt), profileId = if (it.profileId in profileIds) it.profileId else fallbackProfile,
                        intensity = it.intensity, endedAt = it.endedAt?.let(Instant::ofEpochMilli), bodyArea = it.bodyArea, relief = it.relief,
                    )
                },
            checkIns =
                b.checkIns.filter { it.profileId in profileIds }.map {
                    CheckIn(it.profileId, LocalDate.ofEpochDay(it.date), it.mood, it.energy, it.sleep, it.pain, it.note)
                },
            measurements =
                b.measurements.filter { it.profileId in profileIds }.map {
                    Measurement(
                        profileId = it.profileId, type = enumOr(it.type, MeasurementType.WEIGHT), value = it.value, value2 = it.value2,
                        context = enumOr(it.context, MeasureContext.NONE), takenAt = Instant.ofEpochMilli(it.takenAt), note = it.note,
                    )
                },
        )
    }
}

/**
 * Serialización del archivo. Sin contraseña es JSON legible; con contraseña es
 * "DOSANA-ENC1" + sal + IV + JSON cifrado con AES-256-GCM (clave PBKDF2-HMAC-SHA256).
 */
object BackupCodec {
    const val FORMAT_VERSION = 1
    private val MAGIC = "DOSANA-ENC1".toByteArray(Charsets.US_ASCII)
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val ITERATIONS = 210_000
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(backup: BackupFile, password: String?): ByteArray {
        val plain = json.encodeToString(BackupFile.serializer(), backup).toByteArray(Charsets.UTF_8)
        if (password.isNullOrEmpty()) return plain
        val random = SecureRandom()
        val salt = ByteArray(SALT_SIZE).also(random::nextBytes)
        val iv = ByteArray(IV_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        return MAGIC + salt + iv + cipher.doFinal(plain)
    }

    fun decode(bytes: ByteArray, password: String?): BackupFile {
        val encrypted = bytes.size > MAGIC.size && bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)
        val plain =
            if (encrypted) {
                if (password.isNullOrEmpty()) throw BackupException(BackupException.Reason.NEEDS_PASSWORD)
                val salt = bytes.copyOfRange(MAGIC.size, MAGIC.size + SALT_SIZE)
                val iv = bytes.copyOfRange(MAGIC.size + SALT_SIZE, MAGIC.size + SALT_SIZE + IV_SIZE)
                val body = bytes.copyOfRange(MAGIC.size + SALT_SIZE + IV_SIZE, bytes.size)
                runCatching {
                    Cipher.getInstance("AES/GCM/NoPadding").run {
                        init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
                        doFinal(body)
                    }
                }.getOrElse { throw BackupException(BackupException.Reason.WRONG_PASSWORD) }
            } else {
                bytes
            }
        val backup =
            runCatching { json.decodeFromString(BackupFile.serializer(), plain.toString(Charsets.UTF_8)) }
                .getOrElse { throw BackupException(BackupException.Reason.NOT_A_BACKUP) }
        if (backup.app != "dosana") throw BackupException(BackupException.Reason.NOT_A_BACKUP)
        if (backup.version > FORMAT_VERSION) throw BackupException(BackupException.Reason.NEWER_VERSION)
        return backup
    }

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
