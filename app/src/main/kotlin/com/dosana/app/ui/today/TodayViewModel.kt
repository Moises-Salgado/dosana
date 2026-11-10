package com.dosana.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosana.app.AppContainer
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.Medication
import com.dosana.app.domain.Adherence
import com.dosana.app.domain.AdherenceStats
import com.dosana.app.domain.DayPeriod
import com.dosana.app.domain.DoseItem
import com.dosana.app.domain.DoseKey
import com.dosana.app.domain.DoseState
import com.dosana.app.domain.Schedule
import com.dosana.app.domain.StockCalculator
import com.dosana.app.domain.StockLevel
import com.dosana.app.domain.StockStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/** Un día de la tira semanal con su adherencia (las tomas futuras no cuentan). */
data class DaySummary(val date: LocalDate, val stats: AdherenceStats)

/** Medicamento SOS con sus tomas del día. */
data class AsNeededItem(val medication: Medication, val taken: List<DoseLog>) {
    val atMax: Boolean get() = medication.maxDailyDoses?.let { taken.size >= it } ?: false
}

data class TodayUiState(
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val date: LocalDate = LocalDate.now(),
    val now: LocalDateTime = LocalDateTime.now(),
    val sections: List<Pair<DayPeriod, List<DoseItem>>> = emptyList(),
    val stats: AdherenceStats = AdherenceStats.EMPTY,
    val next: DoseItem? = null,
    val stockAlerts: List<Pair<Medication, StockStatus>> = emptyList(),
    val hasMedications: Boolean = false,
    val asNeeded: List<AsNeededItem> = emptyList(),
    val week: List<DaySummary> = emptyList(),
    /** Días seguidos con todas las tomas (solo se calcula para hoy). */
    val streak: Int = 0,
    /** Adherencia de los últimos 7 días y de los 7 anteriores (resumen semanal de los domingos). */
    val week7: AdherenceStats = AdherenceStats.EMPTY,
    val previousWeek7: AdherenceStats = AdherenceStats.EMPTY,
) {
    val isToday: Boolean get() = date == today
    val isPast: Boolean get() = date.isBefore(today)
}

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val container: AppContainer) : ViewModel() {
    private val treatment = container.treatment
    private val selected = MutableStateFlow<LocalDate?>(null)

    /** Reloj que se actualiza cada 30 s para recalcular atrasos y cambios de día. */
    private val now =
        flow {
            while (true) {
                emit(LocalDateTime.now(container.clock()).withSecond(0).withNano(0))
                delay(30_000)
            }
        }.distinctUntilChanged().shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    init {
        // Un día elegido en el historial se abre aquí.
        viewModelScope.launch {
            container.selectedDay.filterNotNull().collect { day ->
                selected.value = day
                container.selectedDay.value = null
            }
        }
    }

    private val window =
        combine(selected, now.map { it.toLocalDate() }.distinctUntilChanged()) { sel, today ->
            val date = sel?.takeIf { !it.isAfter(today.plusDays(7)) } ?: today
            val anchor = if (date.isBefore(today.minusDays(6))) minOf(date.plusDays(3), today) else today
            Triple(today, date, anchor.minusDays(6))
        }.distinctUntilChanged()

    private val logs =
        window.flatMapLatest { (today, date, stripStart) ->
            val from = minOf(date, stripStart, today.minusDays(maxOf(StockCalculator.AS_NEEDED_WINDOW_DAYS, Adherence.STREAK_WINDOW_DAYS))).minusDays(1)
            treatment.observeLogs(from, maxOf(date, today))
        }

    private val meds = container.settings.activeProfileId.flatMapLatest { treatment.observeActiveMedications(it) }

    val state: StateFlow<TodayUiState> =
        combine(meds, logs, now, window) { meds, logs, current, (today, date, stripStart) ->
            val items = Schedule.itemsOn(meds, logs, date, current)
            val scheduled = meds.filter { !Schedule.isAsNeeded(it) }
            TodayUiState(
                loading = false,
                today = today,
                date = date,
                now = current,
                sections =
                    DayPeriod.entries.mapNotNull { period ->
                        items.filter { DayPeriod.of(it.dose.time) == period }.takeIf { it.isNotEmpty() }?.let { period to it }
                    },
                stats = if (date.isAfter(today)) AdherenceStats.EMPTY else Adherence.forRange(scheduled, logs, date, date, current, container.clock().zone),
                next = if (date == today) items.firstOrNull { it.state == DoseState.PENDING } else null,
                stockAlerts =
                    meds.map { it to StockCalculator.status(it, today, StockCalculator.observedDailyUse(it, logs, today)) }
                        .filter { it.second.level == StockLevel.LOW || it.second.level == StockLevel.OUT },
                hasMedications = meds.isNotEmpty(),
                asNeeded = meds.filter { Schedule.isAsNeeded(it) }.map { AsNeededItem(it, Schedule.asNeededTakenOn(it, logs, date)) },
                week =
                    (0..6L).map { stripStart.plusDays(it) }.map { day ->
                        DaySummary(day, Adherence.forRange(scheduled, logs, day, day, current, container.clock().zone))
                    },
                streak = if (date == today) Adherence.streak(scheduled, logs, today, current, container.clock().zone) else 0,
                week7 = if (date == today) Adherence.forRange(scheduled, logs, today.minusDays(6), today, current, container.clock().zone) else AdherenceStats.EMPTY,
                previousWeek7 = if (date == today) Adherence.forRange(scheduled, logs, today.minusDays(13), today.minusDays(7), current, container.clock().zone) else AdherenceStats.EMPTY,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun select(date: LocalDate) {
        selected.value = date
    }

    /** Registra tomas; las de días anteriores quedan a su hora programada. */
    fun takeAll(items: List<DoseItem>) =
        viewModelScope.launch {
            val today = LocalDate.now(container.clock())
            items.forEach { item ->
                val at = if (item.dose.date.isBefore(today)) item.dose.dateTime.atZone(container.clock().zone).toInstant() else null
                treatment.take(item.dose.key, at)
            }
        }

    fun undoAll(keys: List<DoseKey>) = viewModelScope.launch { keys.forEach { treatment.undo(it) } }

    fun skip(key: DoseKey) = viewModelScope.launch { treatment.skip(key) }

    fun undo(key: DoseKey) = viewModelScope.launch { treatment.undo(key) }

    fun takeAsNeeded(medication: Medication, onLogged: (DoseKey) -> Unit) =
        viewModelScope.launch { treatment.takeAsNeeded(medication.id, Instant.now(container.clock()))?.let(onLogged) }
}
