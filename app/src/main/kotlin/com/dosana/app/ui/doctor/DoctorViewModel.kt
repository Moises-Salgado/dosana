package com.dosana.app.ui.doctor

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosana.app.AppContainer
import com.dosana.app.R
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.toPatient
import com.dosana.app.domain.ClinicalReport
import com.dosana.app.domain.HealthUnits
import com.dosana.app.domain.PatientProfile
import com.dosana.app.domain.ReportBuilder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime

/** Periodos rápidos del reporte; todos terminan hoy. */
enum class PeriodPreset(@StringRes val label: Int, val days: Int) {
    WEEK(R.string.period_7, 7),
    TWO_WEEKS(R.string.period_14, 14),
    MONTH(R.string.period_30, 30),
    QUARTER(R.string.period_90, 90),
    HALF_YEAR(R.string.period_180, 180),
    YEAR(R.string.period_365, 365),
}

/** Periodo elegido: un preset o fechas libres ([preset] = null). */
data class ReportPeriod(val from: LocalDate, val to: LocalDate, val preset: PeriodPreset?) {
    companion object {
        fun of(preset: PeriodPreset, today: LocalDate) = ReportPeriod(today.minusDays(preset.days - 1L), today, preset)
    }
}

data class DoctorUiState(
    val loading: Boolean = true,
    val period: ReportPeriod = ReportPeriod.of(PeriodPreset.MONTH, LocalDate.now()),
    val report: ClinicalReport? = null,
    val text: String = "",
    val profile: PatientProfile = PatientProfile(),
    /** Mediciones del periodo, para los gráficos del PDF. */
    val measurements: List<Measurement> = emptyList(),
    val units: HealthUnits = HealthUnits(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class DoctorViewModel(private val container: AppContainer) : ViewModel() {
    private val today: LocalDate get() = LocalDate.now(container.clock())
    private val period = MutableStateFlow(ReportPeriod.of(PeriodPreset.MONTH, today))

    val state: StateFlow<DoctorUiState> =
        combine(period, container.settings.activeProfileId) { p, profile -> p to profile }
            .flatMapLatest { (p, profileId) ->
                combine(
                    combine(container.treatment.observeMedications(profileId), container.treatment.observeLogs(p.from, p.to)) { m, l -> m to l },
                    container.health.observeEffects(profileId),
                    container.health.observeCheckIns(profileId, p.from, p.to),
                    container.health.observeMeasurements(profileId),
                    combine(container.profiles.observeActive(), container.settings.settings) { prof, s -> prof to s },
                ) { (meds, logs), effects, checkIns, measurements, (profile, settings) ->
                    val c = container.clock()
                    val patient = profile?.toPatient() ?: PatientProfile()
                    val report =
                        ReportBuilder.build(meds, logs, effects, patient, p.from, p.to, LocalDateTime.now(c), c.zone, checkIns, measurements)
                    val start = report.from.atStartOfDay(c.zone).toInstant()
                    val end = report.to.plusDays(1).atStartOfDay(c.zone).toInstant()
                    DoctorUiState(
                        loading = false,
                        period = p,
                        report = report,
                        text = ReportBuilder.toText(report, c.zone, units = settings.units),
                        profile = patient,
                        measurements = measurements.filter { !it.takenAt.isBefore(start) && it.takenAt.isBefore(end) },
                        units = settings.units,
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DoctorUiState(period = period.value))

    fun today(): LocalDate = today

    fun setPreset(preset: PeriodPreset) {
        period.value = ReportPeriod.of(preset, today)
    }

    fun setCustom(from: LocalDate, to: LocalDate) {
        val end = minOf(maxOf(from, to), today)
        period.value = ReportPeriod(minOf(from, to, end), end, preset = null)
    }
}
