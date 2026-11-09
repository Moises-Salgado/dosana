package com.farmatrack.app.data

import androidx.room.withTransaction
import com.farmatrack.app.data.db.AppDatabase
import com.farmatrack.app.data.db.DoseLog
import com.farmatrack.app.data.db.DoseStatus
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.data.db.SideEffect
import com.farmatrack.app.domain.DoseKey
import com.farmatrack.app.domain.StockCalculator
import com.farmatrack.app.domain.StockLevel
import com.farmatrack.app.notifications.Notifier
import com.farmatrack.app.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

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
    private val effects = db.sideEffectDao()

    fun observeMedications(): Flow<List<Medication>> = medications.observeAll()

    fun observeActiveMedications(): Flow<List<Medication>> = medications.observeActive()

    fun observeLogs(from: LocalDate, to: LocalDate): Flow<List<DoseLog>> = logs.observeRange(from, to)

    fun observeSideEffects(): Flow<List<SideEffect>> = effects.observeAll()

    suspend fun medication(id: Long): Medication? = medications.getById(id)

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

    /** Marca la toma como tomada y descuenta el stock. Repetirla no descuenta dos veces. */
    suspend fun take(key: DoseKey) {
        val now = Instant.now(clock())
        var updated: Medication? = null
        db.withTransaction {
            val med = medications.getById(key.medicationId) ?: return@withTransaction
            val existing = logs.find(key.medicationId, key.date, key.minuteOfDay)
            if (existing?.status == DoseStatus.TAKEN) return@withTransaction
            logs.upsert(
                DoseLog(
                    id = existing?.id ?: 0,
                    medicationId = med.id,
                    date = key.date,
                    minuteOfDay = key.minuteOfDay,
                    status = DoseStatus.TAKEN,
                    actionAt = now,
                    amount = med.doseAmount,
                ),
            )
            val newStock = StockCalculator.afterDose(med.stock, med.doseAmount)
            medications.setStock(med.id, newStock)
            updated = med.copy(stock = newStock)
        }
        notifier.cancelDose(key)
        updated?.let(::checkLowStock)
        reminders.reconcile()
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

    suspend fun addSideEffect(effect: SideEffect) {
        effects.insert(effect)
    }

    suspend fun deleteSideEffect(id: Long) = effects.delete(id)

    private fun checkLowStock(medication: Medication) {
        val today = LocalDate.now(clock())
        val status = StockCalculator.status(medication, today)
        if (status.level == StockLevel.LOW || status.level == StockLevel.OUT) {
            notifier.showLowStockOncePerDay(medication, status, today)
        }
    }
}
