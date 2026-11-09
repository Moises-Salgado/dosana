package com.farmatrack.app.domain

import com.farmatrack.app.data.db.Days
import com.farmatrack.app.data.db.Medication
import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.roundToLong

enum class StockLevel { OK, LOW, OUT, NO_SCHEDULE }

data class StockStatus(
    /** Unidades consumidas por día en promedio (considera los días de la semana activos). */
    val dailyUse: Double,
    /** Días completos que alcanza el stock actual; null si no hay horario. */
    val daysLeft: Int?,
    /** Último día cubierto por el stock actual. */
    val runOutDate: LocalDate?,
    val level: StockLevel,
    val monthlyUnits: Double,
    /** Gasto mensual proyectado en centésimas de la moneda; null sin precio o sin unidades por caja. */
    val monthlyCost: Long?,
    val boxesPerMonth: Double?,
)

object StockCalculator {
    const val DAYS_PER_MONTH = 30.0
    private const val EPSILON = 1e-9

    fun dailyUse(medication: Medication): Double {
        if (!medication.active || medication.times.isEmpty()) return 0.0
        val activeDays = Days.count(medication.daysMask)
        if (activeDays == 0) return 0.0
        return medication.doseAmount * medication.times.distinct().size * activeDays / 7.0
    }

    fun status(medication: Medication, today: LocalDate): StockStatus {
        val daily = dailyUse(medication)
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
        val level =
            when {
                medication.stock + EPSILON < medication.doseAmount -> StockLevel.OUT
                daysLeft <= medication.lowStockDays -> StockLevel.LOW
                else -> StockLevel.OK
            }
        val runOut = if (daysLeft > 0) today.plusDays(daysLeft.toLong() - 1) else today
        return StockStatus(daily, daysLeft, runOut, level, monthlyUnits, monthlyCost, boxesPerMonth)
    }

    /** Resta una toma al stock sin bajar de cero y redondeando a centésimas. */
    fun afterDose(stock: Double, dose: Double): Double = round2((stock - dose).coerceAtLeast(0.0))

    fun round2(value: Double): Double = (value * 100).roundToLong() / 100.0
}
