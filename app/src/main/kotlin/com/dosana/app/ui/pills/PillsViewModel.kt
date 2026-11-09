package com.dosana.app.ui.pills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosana.app.AppContainer
import com.dosana.app.data.db.Medication
import com.dosana.app.domain.MoneyFormat
import com.dosana.app.domain.StockCalculator
import com.dosana.app.domain.StockLevel
import com.dosana.app.domain.StockStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class PillItem(val medication: Medication, val status: StockStatus)

data class PillsUiState(
    val loading: Boolean = true,
    val items: List<PillItem> = emptyList(),
    val money: MoneyFormat = MoneyFormat("USD"),
    val monthlyTotal: Long = 0,
    val pricedCount: Int = 0,
    val lowCount: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class PillsViewModel(container: AppContainer) : ViewModel() {
    private val treatment = container.treatment
    private val clock = container.clock

    val state: StateFlow<PillsUiState> =
        container.settings.activeProfileId.flatMapLatest { profile ->
            val today = LocalDate.now(clock())
            combine(
                treatment.observeMedications(profile),
                treatment.observeLogs(today.minusDays(StockCalculator.AS_NEEDED_WINDOW_DAYS), today),
                container.settings.settings,
            ) { meds, logs, settings ->
                val items = meds.map { PillItem(it, StockCalculator.status(it, today, StockCalculator.observedDailyUse(it, logs, today))) }
                val active = items.filter { it.medication.active }
                PillsUiState(
                    loading = false,
                    items =
                        items.sortedWith(
                            compareBy<PillItem>({ !it.medication.active }, { levelOrder(it.status.level) }, { it.status.daysLeft ?: Int.MAX_VALUE }),
                        ),
                    money = MoneyFormat(settings.currency),
                    monthlyTotal = active.sumOf { it.status.monthlyCost ?: 0L },
                    pricedCount = active.count { it.status.monthlyCost != null },
                    lowCount = active.count { it.status.level == StockLevel.LOW || it.status.level == StockLevel.OUT },
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PillsUiState())

    fun refill(id: Long, units: Double) = viewModelScope.launch { treatment.refill(id, units) }

    fun setStock(id: Long, units: Double) = viewModelScope.launch { treatment.setStock(id, units) }

    private fun levelOrder(level: StockLevel) =
        when (level) {
            StockLevel.OUT -> 0
            StockLevel.LOW -> 1
            StockLevel.OK -> 2
            StockLevel.NO_SCHEDULE -> 3
        }
}
