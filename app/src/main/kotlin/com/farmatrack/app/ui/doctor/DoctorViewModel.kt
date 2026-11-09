package com.farmatrack.app.ui.doctor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.farmatrack.app.AppContainer
import com.farmatrack.app.domain.ClinicalReport
import com.farmatrack.app.domain.PatientProfile
import com.farmatrack.app.domain.ReportBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime

data class DoctorUiState(
    val loading: Boolean = true,
    val weeks: Int = 4,
    val report: ClinicalReport? = null,
    val text: String = "",
    val profile: PatientProfile = PatientProfile(),
)

class DoctorViewModel(private val container: AppContainer) : ViewModel() {
    private val weeks = MutableStateFlow(4)
    private val today = LocalDate.now(container.clock())

    val state: StateFlow<DoctorUiState> =
        combine(
            weeks,
            container.treatment.observeMedications(),
            container.treatment.observeLogs(today.minusDays(8L * 7), today.plusDays(1)),
            container.treatment.observeSideEffects(),
            container.settings.settings,
        ) { w, meds, logs, effects, settings ->
            val c = container.clock()
            val report = ReportBuilder.build(meds, logs, effects, settings.profile, w, LocalDateTime.now(c), c.zone)
            DoctorUiState(
                loading = false,
                weeks = w,
                report = report,
                text = ReportBuilder.toText(report, c.zone),
                profile = settings.profile,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DoctorUiState())

    fun setWeeks(value: Int) {
        weeks.value = value
    }
}
