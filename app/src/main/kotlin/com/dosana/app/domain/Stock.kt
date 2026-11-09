package com.dosana.app.domain

import com.dosana.app.data.db.Days
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.ScheduleType
import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.roundToLong

enum class StockLevel { OK, LOW, OUT, NO_SCHEDULE }

data class StockStatus(
    /** Unidades consumidas por día en promedio. */
    val dailyUse: Double,
    /** Días completos que alcanza el stock actual; null si no hay consumo estimable. */
    val daysLeft: Int?,
    /** Último día cubierto por el stock actual. */
    val runOutDate: LocalDate?,
    val level: StockLevel,
    val monthlyUnits: Double,
    /** Gasto mensual proyectado en centésimas de la moneda; null sin precio o sin unidades por caja. */
    val monthlyCost: Long?,
    val boxesPerMonth: Double?,
    /** true si el consumo se estimó a partir de las tomas SOS registradas. */
    val estimatedFromHistory: Boolean = false,
)

object StockCalculator {
    const val DAYS_PER_MONTH = 30.0

    /** Ventana para estimar el consumo de un medicamento SOS. */
    const val AS_NEEDED_WINDOW_DAYS = 30L
    private const val EPSILON = 1e-9

    /** Fracción de los días en que hay tomas (1 = todos los días). */
    fun scheduledDayShare(medication: Medication): Double =
        when (medication.scheduleType) {
            ScheduleType.DAILY -> Days.count(medication.daysMask) / 7.0
            ScheduleType.EVERY_N_DAYS -> 1.0 / medication.intervalDays.coerceAtLeast(1)
            ScheduleType.CYCLE -> {
                val period = medication.cycleOnDays + medication.cycleOffDays
                if (period <= 0) 0.0 else medication.cycleOnDays.toDouble() / period
            }
            ScheduleType.AS_NEEDED -> 0.0
        }

    /** Unidades por día con horario, usando las dosis vigentes en [today]. */
    fun dailyUse(medication: Medication, today: LocalDate = LocalDate.now()): Double {
        if (!medication.active || medication.times.isEmpty() || Schedule.isAsNeeded(medication)) return 0.0
        val perScheduledDay = medication.times.distinct().sumOf { Schedule.amountFor(medication, today, it) }
        return perScheduledDay * scheduledDayShare(medication)
    }

    /** Consumo diario promedio de un SOS según sus tomas de los últimos [AS_NEEDED_WINDOW_DAYS] días. */
    fun observedDailyUse(medication: Medication, logs: List<DoseLog>, today: LocalDate): Double? {
        val from = today.minusDays(AS_NEEDED_WINDOW_DAYS - 1)
        val taken = logs.filter { it.medicationId == medication.id && it.status == DoseStatus.TAKEN && !it.date.isBefore(from) }
        if (taken.isEmpty()) return null
        return taken.sumOf { it.amount } / AS_NEEDED_WINDOW_DAYS
    }

    /**
     * Estado del stock. Para medicamentos SOS se puede pasar [observedUse] (ver [observedDailyUse])
     * para estimar cuánto dura según el uso real.
     */
    fun status(medication: Medication, today: LocalDate, observedUse: Double? = null): StockStatus {
        val scheduled = dailyUse(medication, today)
        val fromHistory = scheduled <= 0.0 && Schedule.isAsNeeded(medication) && medication.active && (observedUse ?: 0.0) > 0.0
        val daily = if (fromHistory) observedUse!! else scheduled
        val monthlyUnits = daily * DAYS_PER_MONTH
        val perBox = medication.unitsPerBox?.takeIf { it > 0 }
        val boxesPerMonth = perBox?.let { monthlyUnits / it }
        val monthlyCost =
            if (boxesPerMonth != null && medication.boxPrice != null) {
                (boxesPerMonth * medication.boxPrice).roundToLong()
            } else {
                null
            }

        if (daily <= 0.0) {
            return StockStatus(0.0, null, null, StockLevel.NO_SCHEDULE, 0.0, monthlyCost, boxesPerMonth)
        }

        val daysLeft = floor(medication.stock / daily + EPSILON).toInt().coerceAtLeast(0)
        val nextDose = Schedule.baseAmountOn(medication, today)
        val level =
            when {
                medication.stock + EPSILON < nextDose -> StockLevel.OUT
                daysLeft <= medication.lowStockDays -> StockLevel.LOW
                else -> StockLevel.OK
            }
        val runOut = if (daysLeft > 0) today.plusDays(daysLeft.toLong() - 1) else today
        return StockStatus(daily, daysLeft, runOut, level, monthlyUnits, monthlyCost, boxesPerMonth, fromHistory)
    }

    /** Resta una toma al stock sin bajar de cero y redondeando a centésimas. */
    fun afterDose(stock: Double, dose: Double): Double = round2((stock - dose).coerceAtLeast(0.0))

    fun round2(value: Double): Double = (value * 100).roundToLong() / 100.0
}
