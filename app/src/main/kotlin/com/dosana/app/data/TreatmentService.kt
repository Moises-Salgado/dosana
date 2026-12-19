package com.dosana.app.data

import androidx.room.withTransaction
import com.dosana.app.data.db.AppDatabase
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.TreatmentPlan
import com.dosana.app.domain.DoseKey
import com.dosana.app.domain.Schedule
import com.dosana.app.domain.StockCalculator
import com.dosana.app.domain.StockLevel
import com.dosana.app.notifications.Notifier
import com.dosana.app.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Punto único para modificar el tratamiento. Cada cambio que afecta a los horarios
 * o al stock vuelve a programar la próxima alarma (reconcile es idempotente).
 */
class TreatmentService(
    private val db: AppDatabase,
    private val reminders: ReminderScheduler,
    private val notifier: Notifier,
    private val clock: () -> Clock,
) {
    private val medications = db.medicationDao()
    private val logs = db.doseLogDao()
    private val plans = db.planDao()

    fun observeMedications(profileId: Long): Flow<List<Medication>> = medications.observeForProfile(profileId)

    fun observeActiveMedications(profileId: Long): Flow<List<Medication>> = medications.observeActiveForProfile(profileId)

    fun observeLogs(from: LocalDate, to: LocalDate): Flow<List<DoseLog>> = logs.observeRange(from, to)

    suspend fun medication(id: Long): Medication? = medications.getById(id)

    fun observePlans(profileId: Long): Flow<List<TreatmentPlan>> = plans.observeForProfile(profileId)

    suspend fun plan(id: Long): TreatmentPlan? = plans.getById(id)

    /**
     * Guarda el tratamiento y deja en él exactamente los medicamentos [medicationIds].
     * No cambia horarios ni stock, así que no hace falta reprogramar alarmas.
     */
    suspend fun savePlan(plan: TreatmentPlan, medicationIds: Set<Long>): Long =
        db.withTransaction {
            val clean = plan.copy(name = plan.name.trim(), doctorName = plan.doctorName.trim(), notes = plan.notes.trim())
            val id =
                if (clean.id == 0L) {
                    plans.insert(clean)
                } else {
                    plans.update(clean)
                    clean.id
                }
            medications.detachFromPlan(id)
            if (medicationIds.isNotEmpty()) medications.attachToPlan(id, medicationIds.toList())
            id
        }

    /** Borra el tratamiento; sus medicamentos quedan sueltos con sus recordatorios intactos. */
    suspend fun deletePlan(id: Long) =
        db.withTransaction {
            medications.detachFromPlan(id)
            plans.delete(id)
        }

    suspend fun saveMedication(medication: Medication): Long {
        val id =
            if (medication.id == 0L) {
                medications.insert(medication)
            } else {
                medications.update(medication)
                medication.id
            }
        reminders.reconcile()
        return id
    }

    suspend fun deleteMedication(id: Long) {
        medications.delete(id)
        notifier.clearLowStockFlag(id)
        reminders.reconcile()
    }

    suspend fun refill(id: Long, units: Double) {
        val med = medications.getById(id) ?: return
        medications.setStock(id, StockCalculator.round2(med.stock + units))
        notifier.clearLowStockFlag(id)
    }

    suspend fun setStock(id: Long, units: Double) {
        medications.setStock(id, StockCalculator.round2(units.coerceAtLeast(0.0)))
        notifier.clearLowStockFlag(id)
    }

    /**
     * Marca la toma como tomada y descuenta su cantidad del stock. Repetirla no descuenta dos veces.
     * [at] permite registrar una toma pasada a la hora en que realmente se tomó.
     */
    suspend fun take(key: DoseKey, at: Instant? = null) {
        val now = at ?: Instant.now(clock())
        var updated: Medication? = null
        db.withTransaction {
            val med = medications.getById(key.medicationId) ?: return@withTransaction
            val existing = logs.find(key.medicationId, key.date, key.minuteOfDay)
            if (existing?.status == DoseStatus.TAKEN) return@withTransaction
            val amount = Schedule.amountFor(med, key.date, key.time)
            logs.upsert(
                DoseLog(
                    id = existing?.id ?: 0,
                    medicationId = med.id,
                    date = key.date,
                    minuteOfDay = key.minuteOfDay,
                    status = DoseStatus.TAKEN,
                    actionAt = now,
                    amount = amount,
                ),
            )
            val newStock = StockCalculator.afterDose(med.stock, amount)
            medications.setStock(med.id, newStock)
            updated = med.copy(stock = newStock)
        }
        notifier.cancelDose(key)
        updated?.let { checkLowStock(it) }
        reminders.reconcile()
    }

    /**
     * Registra una toma "según necesidad" en el minuto de [at] (si ese minuto ya tiene una,
     * usa el siguiente libre). Devuelve la clave registrada.
     */
    suspend fun takeAsNeeded(medicationId: Long, at: Instant = Instant.now(clock())): DoseKey? {
        var key: DoseKey? = null
        var updated: Medication? = null
        db.withTransaction {
            val med = medications.getById(medicationId) ?: return@withTransaction
            val local = LocalDateTime.ofInstant(at, clock().zone)
            var minute = local.hour * 60 + local.minute
            while (minute < MINUTES_PER_DAY && logs.find(med.id, local.toLocalDate(), minute) != null) minute++
            if (minute >= MINUTES_PER_DAY) return@withTransaction
            val amount = Schedule.baseAmountOn(med, local.toLocalDate())
            logs.upsert(
                DoseLog(
                    medicationId = med.id,
                    date = local.toLocalDate(),
                    minuteOfDay = minute,
                    status = DoseStatus.TAKEN,
                    actionAt = at,
                    amount = amount,
                ),
            )
            val newStock = StockCalculator.afterDose(med.stock, amount)
            medications.setStock(med.id, newStock)
            updated = med.copy(stock = newStock)
            key = DoseKey(med.id, local.toLocalDate(), minute)
        }
        updated?.let { checkLowStock(it) }
        return key
    }

    /** Marca la toma como omitida; si estaba tomada, devuelve la cantidad al stock. */
    suspend fun skip(key: DoseKey) {
        val now = Instant.now(clock())
        db.withTransaction {
            val med = medications.getById(key.medicationId) ?: return@withTransaction
            val existing = logs.find(key.medicationId, key.date, key.minuteOfDay)
            if (existing?.status == DoseStatus.TAKEN) {
                medications.setStock(med.id, StockCalculator.round2(med.stock + existing.amount))
            }
            logs.upsert(
                DoseLog(
                    id = existing?.id ?: 0,
                    medicationId = med.id,
                    date = key.date,
                    minuteOfDay = key.minuteOfDay,
                    status = DoseStatus.SKIPPED,
                    actionAt = now,
                    amount = 0.0,
                ),
            )
        }
        notifier.cancelDose(key)
        reminders.reconcile()
    }

    /** Deshace el registro (tomada u omitida) y repone el stock si correspondía. */
    suspend fun undo(key: DoseKey) {
        db.withTransaction {
            val existing = logs.find(key.medicationId, key.date, key.minuteOfDay) ?: return@withTransaction
            if (existing.status == DoseStatus.TAKEN) {
                medications.getById(key.medicationId)?.let { med ->
                    medications.setStock(med.id, StockCalculator.round2(med.stock + existing.amount))
                }
            }
            logs.delete(existing.id)
        }
        reminders.reconcile()
    }

    private suspend fun checkLowStock(medication: Medication) {
        val today = LocalDate.now(clock())
        val observed =
            if (Schedule.isAsNeeded(medication)) {
                StockCalculator.observedDailyUse(medication, logs.getRange(today.minusDays(StockCalculator.AS_NEEDED_WINDOW_DAYS), today), today)
            } else {
                null
            }
        val status = StockCalculator.status(medication, today, observed)
        if (status.level == StockLevel.LOW || status.level == StockLevel.OUT) {
            notifier.showLowStockOncePerDay(medication, status, today)
        }
    }

    private companion object {
        const val MINUTES_PER_DAY = 24 * 60
    }
}
