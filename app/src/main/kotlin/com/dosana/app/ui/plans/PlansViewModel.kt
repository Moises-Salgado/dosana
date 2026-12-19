package com.dosana.app.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosana.app.AppContainer
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.TreatmentPlan
import com.dosana.app.domain.PlanCalculator
import com.dosana.app.domain.PlanProgress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class PlansUiState(
    val loading: Boolean = true,
    val profileId: Long = 1,
    val today: LocalDate = LocalDate.now(),
    /** En curso primero; los terminados al final. */
    val plans: List<PlanProgress> = emptyList(),
    /** Todos los medicamentos del perfil, para elegir cuáles van en cada tratamiento. */
    val medications: List<Medication> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class PlansViewModel(container: AppContainer) : ViewModel() {
    private val treatment = container.treatment
    private val clock = container.clock

    val state: StateFlow<PlansUiState> =
        container.settings.activeProfileId.flatMapLatest { profile ->
            combine(treatment.observePlans(profile), treatment.observeMedications(profile)) { plans, meds ->
                val today = LocalDate.now(clock())
                val byPlan = meds.groupBy { it.planId }
                val progress = plans.map { PlanCalculator.progress(it, byPlan[it.id].orEmpty(), today) }
                PlansUiState(
                    loading = false,
                    profileId = profile,
                    today = today,
                    plans = progress.sortedWith(compareBy<PlanProgress> { it.finished }.thenByDescending { it.plan.startDate }),
                    medications = meds,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlansUiState())

    fun save(plan: TreatmentPlan, medicationIds: Set<Long>) = viewModelScope.launch { treatment.savePlan(plan, medicationIds) }

    fun delete(id: Long) = viewModelScope.launch { treatment.deletePlan(id) }
}
