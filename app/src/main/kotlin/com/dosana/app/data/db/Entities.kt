package com.dosana.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// Todos los enums se guardan por nombre en la base de datos: no renombrar sus constantes.

/** Presentación del medicamento; define cómo se nombra cada unidad. */
enum class MedForm { TABLET, CAPSULE, DROPS, SYRUP, SACHET, INHALER, INJECTION, CREAM, OTHER }

/** Ícono que identifica al medicamento. AUTO usa el de su presentación. */
enum class PillIcon {
    AUTO,
    TABLET_ROUND,
    TABLET_SCORED,
    TABLET_OVAL,
    CAPLET,
    CAPSULE,
    SOFTGEL,
    DROPS,
    SYRUP,
    INHALER,
    INJECTION,
    CREAM,
    SACHET,
    PATCH,
    HEART,
    BRAIN,
    SLEEP,
    VITAMIN,
    BLOOD,
    EYE,
}

enum class DoseStatus { TAKEN, SKIPPED }

enum class Severity {
    MILD,
    MODERATE,
    SEVERE,
    ;

    companion object {
        /** Intensidad 0–10 → severidad: 0–3 leve, 4–6 moderada, 7–10 severa. */
        fun fromIntensity(intensity: Int): Severity =
            when {
                intensity <= 3 -> MILD
                intensity <= 6 -> MODERATE
                else -> SEVERE
            }

        fun defaultIntensity(severity: Severity): Int =
            when (severity) {
                MILD -> 2
                MODERATE -> 5
                SEVERE -> 8
            }
    }
}

/** Cómo se repite un tratamiento. */
enum class ScheduleType {
    /** Horarios fijos en los días de la semana elegidos. */
    DAILY,

    /** Horarios fijos cada [Medication.intervalDays] días desde el inicio (semanal = 7). */
    EVERY_N_DAYS,

    /** [Medication.cycleOnDays] días de toma y [Medication.cycleOffDays] de descanso (p. ej. 21/7). */
    CYCLE,

    /** Sin horario: se registra cada vez que se toma (SOS). */
    AS_NEEDED,
}

/** Desde [from] (incluido) la dosis por toma pasa a ser [amount]. */
data class TaperStep(val from: LocalDate, val amount: Double)

/** Días de la semana como máscara de bits: lunes = bit 0 … domingo = bit 6. */
object Days {
    const val ALL = 0b1111111

    fun bit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bit(day) != 0

    fun count(mask: Int): Int = Integer.bitCount(mask and ALL)
}

/** Persona cuyos tratamientos se registran (el usuario o alguien a su cuidado). */
@Entity(tableName = "profiles")
data class Profile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val colorIndex: Int = 0,
    val birthDate: LocalDate? = null,
    val conditions: String = "",
    val allergies: String = "",
    val doctorName: String = "",
    val doctorEmail: String = "",
    val doctorPhone: String = "",
    val createdAt: Instant = Instant.now(),
)

@Entity(tableName = "medications", indices = [Index(value = ["profileId"])])
data class Medication(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Concentración libre, p. ej. "850 mg". */
    val strength: String = "",
    val form: MedForm = MedForm.TABLET,
    /** Unidades por toma (admite fracciones: 0.5 = media pastilla). */
    val doseAmount: Double = 1.0,
    val times: List<LocalTime> = emptyList(),
    val daysMask: Int = Days.ALL,
    val instructions: String = "",
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    /** Unidades disponibles en casa. */
    val stock: Double = 0.0,
    val unitsPerBox: Int? = null,
    /** Precio por caja en centésimas de la unidad monetaria (3.990 pesos = 399000), sea cual sea la moneda. */
    val boxPrice: Long? = null,
    /** Avisar cuando el stock alcance para esta cantidad de días o menos. */
    val lowStockDays: Int = 7,
    val colorIndex: Int = 0,
    @ColumnInfo(defaultValue = "AUTO") val icon: PillIcon = PillIcon.AUTO,
    val notes: String = "",
    val active: Boolean = true,
    val createdAt: Instant = Instant.now(),
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1,
    @ColumnInfo(defaultValue = "DAILY") val scheduleType: ScheduleType = ScheduleType.DAILY,
    @ColumnInfo(defaultValue = "2") val intervalDays: Int = 2,
    @ColumnInfo(defaultValue = "21") val cycleOnDays: Int = 21,
    @ColumnInfo(defaultValue = "7") val cycleOffDays: Int = 7,
    /** Dosis distinta para algunos horarios ("20:00" → 2); los demás usan [doseAmount]. */
    @ColumnInfo(defaultValue = "") val timeDoses: Map<LocalTime, Double> = emptyMap(),
    /** Dosis escalonada: desde cada fecha rige esa cantidad por toma. */
    @ColumnInfo(defaultValue = "") val taperSteps: List<TaperStep> = emptyList(),
    /** Solo SOS: máximo de tomas por día (null = sin límite). */
    val maxDailyDoses: Int? = null,
    /** Tratamiento (receta) al que pertenece; null si va suelto. */
    val planId: Long? = null,
)

/**
 * Tratamiento: agrupa los medicamentos de una misma receta o indicación médica
 * (p. ej. "Rinitis, dic 2026") para seguir su avance y cuándo termina cada uno.
 */
@Entity(tableName = "treatment_plans", indices = [Index(value = ["profileId"])])
data class TreatmentPlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    /** Médico o centro que lo indicó. */
    val doctorName: String = "",
    val startDate: LocalDate,
    val notes: String = "",
    val createdAt: Instant = Instant.now(),
)

@Entity(
    tableName = "dose_logs",
    foreignKeys = [
        ForeignKey(
            entity = Medication::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["medicationId", "date", "minuteOfDay"], unique = true),
        Index(value = ["date"]),
    ],
)
data class DoseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationId: Long,
    val date: LocalDate,
    val minuteOfDay: Int,
    val status: DoseStatus,
    val actionAt: Instant,
    /** Cantidad descontada del stock (0 si se omitió). */
    val amount: Double,
)

@Entity(
    tableName = "side_effects",
    foreignKeys = [
        ForeignKey(
            entity = Medication::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["medicationId"]), Index(value = ["occurredAt"]), Index(value = ["profileId"])],
)
data class SideEffect(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationId: Long?,
    /** Copia del nombre por si el medicamento se elimina después. */
    val medicationName: String?,
    val symptom: String,
    val severity: Severity,
    val notes: String = "",
    val occurredAt: Instant,
    @ColumnInfo(defaultValue = "1") val profileId: Long = 1,
    /** Intensidad 0–10; null en registros anteriores a la escala (se usa la severidad). */
    val intensity: Int? = null,
    /** Cuándo terminó el episodio; null si sigue o no se registró. */
    val endedAt: Instant? = null,
    @ColumnInfo(defaultValue = "") val bodyArea: String = "",
    /** Qué ayudó a aliviarlo. */
    @ColumnInfo(defaultValue = "") val relief: String = "",
    /** Foto guardada en el almacenamiento interno de la app (nombre de archivo). */
    val photoFile: String? = null,
    /** Próxima pregunta "¿sigue el síntoma?"; null si no hay seguimiento pendiente. */
    val followUpAt: Instant? = null,
) {
    val effectiveIntensity: Int get() = intensity ?: Severity.defaultIntensity(severity)
}

/** Registro diario breve: escalas de 1 a 5 (ánimo, energía, sueño) y dolor de 0 a 10. */
@Entity(tableName = "check_ins", primaryKeys = ["profileId", "date"])
data class CheckIn(
    val profileId: Long,
    val date: LocalDate,
    val mood: Int? = null,
    val energy: Int? = null,
    val sleep: Int? = null,
    val pain: Int? = null,
    val note: String = "",
    val updatedAt: Instant = Instant.now(),
)

enum class MeasurementType { BLOOD_PRESSURE, GLUCOSE, WEIGHT, HEART_RATE, TEMPERATURE, OXYGEN }

enum class MeasureContext { NONE, FASTING, AFTER_MEAL, BEFORE_SLEEP, RESTING, AFTER_EXERCISE }

/**
 * Medición de salud en unidades canónicas: mmHg, mg/dL, kg, lpm, °C y %.
 * La conversión a mmol/L, lb o °F es solo de presentación.
 */
@Entity(tableName = "measurements", indices = [Index(value = ["profileId"]), Index(value = ["takenAt"])])
data class Measurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val type: MeasurementType,
    /** Valor principal (en presión: sistólica). */
    val value: Double,
    /** Valor secundario (en presión: diastólica). */
    val value2: Double? = null,
    val context: MeasureContext = MeasureContext.NONE,
    val takenAt: Instant,
    val note: String = "",
)
