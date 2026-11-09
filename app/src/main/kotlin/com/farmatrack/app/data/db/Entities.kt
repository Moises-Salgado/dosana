package com.farmatrack.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Presentación del medicamento; define cómo se nombra cada unidad. */
enum class MedForm(val label: String, val unitSingular: String, val unitPlural: String) {
    TABLET("Comprimido", "comprimido", "comprimidos"),
    CAPSULE("Cápsula", "cápsula", "cápsulas"),
    DROPS("Gotas", "gota", "gotas"),
    SYRUP("Jarabe", "ml", "ml"),
    SACHET("Sobre", "sobre", "sobres"),
    INHALER("Inhalador", "puff", "puffs"),
    INJECTION("Inyección", "dosis", "dosis"),
    CREAM("Crema / gel", "aplicación", "aplicaciones"),
    OTHER("Otro", "unidad", "unidades"),
}

enum class DoseStatus { TAKEN, SKIPPED }

enum class Severity(val label: String, val description: String) {
    MILD("Leve", "Molesta, pero no interfiere con tu día"),
    MODERATE("Moderado", "Interfiere con algunas actividades"),
    SEVERE("Severo", "Te impide hacer tu rutina o te preocupa"),
}

/** Días de la semana como máscara de bits: lunes = bit 0 … domingo = bit 6. */
object Days {
    const val ALL = 0b1111111

    fun bit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bit(day) != 0

    fun count(mask: Int): Int = Integer.bitCount(mask and ALL)
}

@Entity(tableName = "medications")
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
    val notes: String = "",
    val active: Boolean = true,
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
    indices = [Index(value = ["medicationId"]), Index(value = ["occurredAt"])],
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
)
