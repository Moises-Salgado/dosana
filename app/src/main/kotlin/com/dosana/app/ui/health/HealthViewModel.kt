package com.dosana.app.ui.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosana.app.AppContainer
import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.SideEffect
import com.dosana.app.domain.HealthUnits
import com.dosana.app.domain.Patterns
import com.dosana.app.domain.SymptomPattern
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class HealthUiState(
    val loading: Boolean = true,
    val profileId: Long = 1,
    val today: LocalDate = LocalDate.now(),
    val effects: List<SideEffect> = emptyList(),
    val groups: List<Pair<LocalDate, List<SideEffect>>> = emptyList(),
    val last30: Map<com.dosana.app.data.db.Severity, Int> = emptyMap(),
    val patterns: List<SymptomPattern> = emptyList(),
    val medications: List<Medication> = emptyList(),
    val checkIns: List<CheckIn> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
    val units: HealthUnits = HealthUnits(),
) {
    val todayCheckIn: CheckIn? get() = checkIns.firstOrNull { it.date == today }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HealthViewModel(private val container: AppContainer) : ViewModel() {
    private val health = container.health
    val zone: ZoneId get() = container.clock().zone

    val state: StateFlow<HealthUiState> =
        container.settings.activeProfileId.flatMapLatest { profile ->
            val today = LocalDate.now(container.clock())
            combine(
                health.observeEffects(profile),
                container.treatment.observeMedications(profile),
                container.treatment.observeLogs(today.minusDays(PATTERN_DAYS), today),
                health.observeCheckIns(profile, today.minusDays(29), today),
                combine(health.observeMeasurements(profile), container.settings.settings) { m, s -> m to s.units },
            ) { effects, meds, logs, checkIns, (measurements, units) ->
                val zone = container.clock().zone
                val since30 = today.minusDays(29).atStartOfDay(zone).toInstant()
                val since60 = today.minusDays(PATTERN_DAYS).atStartOfDay(zone).toInstant()
                val recent = effects.filter { !it.occurredAt.isBefore(since30) }
                HealthUiState(
                    loading = false,
                    profileId = profile,
                    today = today,
                    effects = effects,
                    groups = effects.groupBy { it.occurredAt.atZone(zone).toLocalDate() }.toList().sortedByDescending { it.first },
                    last30 = com.dosana.app.data.db.Severity.entries.associateWith { s -> recent.count { it.severity == s } },
                    patterns = Patterns.symptomAfterDose(effects.filter { !it.occurredAt.isBefore(since60) }, logs, meds.filter { it.active }),
                    medications = meds.filter { it.active },
                    checkIns = checkIns,
                    measurements = measurements,
                    units = units,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HealthUiState())

    fun saveEffect(effect: SideEffect) = viewModelScope.launch { health.saveEffect(effect) }

    fun deleteEffect(id: Long) = viewModelScope.launch { health.deleteEffect(id) }

    fun endEffect(id: Long) = viewModelScope.launch { health.endEffect(id, Instant.now(container.clock())) }

    fun saveCheckIn(checkIn: CheckIn) = viewModelScope.launch { health.saveCheckIn(checkIn) }

    fun addMeasurement(measurement: Measurement) = viewModelScope.launch { health.addMeasurement(measurement) }

    fun deleteMeasurement(id: Long) = viewModelScope.launch { health.deleteMeasurement(id) }

    suspend fun importPhoto(uri: android.net.Uri): String? = health.importPhoto(uri)

    fun photoFile(name: String) = health.photoFile(name)

    private companion object {
        const val PATTERN_DAYS = 60L
    }
}
