package com.farmatrack.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.farmatrack.app.AppContainer
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.domain.Adherence
import com.farmatrack.app.domain.AdherenceStats
import com.farmatrack.app.domain.DayPeriod
import com.farmatrack.app.domain.DoseItem
import com.farmatrack.app.domain.DoseKey
import com.farmatrack.app.domain.DoseState
import com.farmatrack.app.domain.Schedule
import com.farmatrack.app.domain.StockCalculator
import com.farmatrack.app.domain.StockLevel
import com.farmatrack.app.domain.StockStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

data class TodayUiState(
    val loading: Boolean = true,
    val date: LocalDate = LocalDate.now(),
    val sections: List<Pair<DayPeriod, List<DoseItem>>> = emptyList(),
    val stats: AdherenceStats = AdherenceStats.EMPTY,
    val next: DoseItem? = null,
    val stockAlerts: List<Pair<Medication, StockStatus>> = emptyList(),
    val hasMedications: Boolean = false,
)

class TodayViewModel(private val container: AppContainer) : ViewModel() {
    private val treatment = container.treatment

    /** Reloj que se actualiza cada 30 s para recalcular atrasos y cambios de día. */
    private val now =
        flow {
            while (true) {
                emit(LocalDateTime.now(container.clock()).withSecond(0).withNano(0))
                delay(30_000)
            }
        }.distinctUntilChanged().shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val todayLogs =
        now.map { it.toLocalDate() }.distinctUntilChanged().flatMapLatest { day -> treatment.observeLogs(day, day) }

    val state: StateFlow<TodayUiState> =
        combine(treatment.observeActiveMedications(), todayLogs, now) { meds, logs, current ->
            val today = current.toLocalDate()
            val items = Schedule.itemsOn(meds, logs, today, current)
            TodayUiState(
                loading = false,
                date = today,
                sections =
                    DayPeriod.entries.mapNotNull { period ->
                        items.filter { DayPeriod.of(it.dose.time) == period }.takeIf { it.isNotEmpty() }?.let { period to it }
                    },
                stats = Adherence.forDay(meds, logs, today),
                next = items.firstOrNull { it.state == DoseState.PENDING },
                stockAlerts =
                    meds.map { it to StockCalculator.status(it, today) }
                        .filter { it.second.level == StockLevel.LOW || it.second.level == StockLevel.OUT },
                hasMedications = meds.isNotEmpty(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun take(key: DoseKey) = viewModelScope.launch { treatment.take(key) }

    fun skip(key: DoseKey) = viewModelScope.launch { treatment.skip(key) }

    fun undo(key: DoseKey) = viewModelScope.launch { treatment.undo(key) }
}
