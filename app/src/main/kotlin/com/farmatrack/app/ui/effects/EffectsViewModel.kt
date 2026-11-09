package com.farmatrack.app.ui.effects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.farmatrack.app.AppContainer
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.data.db.Severity
import com.farmatrack.app.data.db.SideEffect
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class EffectsUiState(
    val loading: Boolean = true,
    val groups: List<Pair<LocalDate, List<SideEffect>>> = emptyList(),
    val last30: Map<Severity, Int> = emptyMap(),
    val medications: List<Medication> = emptyList(),
)

class EffectsViewModel(private val container: AppContainer) : ViewModel() {
    private val treatment = container.treatment

    val state: StateFlow<EffectsUiState> =
        combine(treatment.observeSideEffects(), treatment.observeActiveMedications()) { effects, meds ->
            val zone = container.clock().zone
            val since = Instant.now(container.clock()).minusSeconds(30L * 24 * 3600)
            val recent = effects.filter { it.occurredAt.isAfter(since) }
            EffectsUiState(
                loading = false,
                groups =
                    effects.groupBy { it.occurredAt.atZone(zone).toLocalDate() }
                        .toList()
                        .sortedByDescending { it.first },
                last30 = Severity.entries.associateWith { s -> recent.count { it.severity == s } },
                medications = meds,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EffectsUiState())

    fun add(
        medication: Medication?,
        symptom: String,
        severity: Severity,
        notes: String,
        occurredAt: Instant,
    ) = viewModelScope.launch {
        treatment.addSideEffect(
            SideEffect(
                medicationId = medication?.id,
                medicationName = medication?.let { if (it.strength.isBlank()) it.name else "${it.name} ${it.strength}" },
                symptom = symptom.trim().replaceFirstChar { it.uppercase() },
                severity = severity,
                notes = notes.trim(),
                occurredAt = occurredAt,
            ),
        )
    }

    fun delete(id: Long) = viewModelScope.launch { treatment.deleteSideEffect(id) }

    fun zone(): ZoneId = container.clock().zone
}
