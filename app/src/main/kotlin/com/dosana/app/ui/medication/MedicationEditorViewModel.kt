package com.dosana.app.ui.medication

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosana.app.AppContainer
import com.dosana.app.data.db.Days
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.TreatmentPlan
import com.dosana.app.data.db.PillIcon
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.data.db.TaperStep
import com.dosana.app.domain.MoneyFormat
import com.dosana.app.domain.Quantities
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class MedicationForm(
    val name: String = "",
    val strength: String = "",
    val form: MedForm = MedForm.TABLET,
    val dose: Double = 1.0,
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val times: List<LocalTime> = listOf(LocalTime.of(8, 0)),
    val daysMask: Int = Days.ALL,
    val intervalDays: Int = 2,
    val cycleOnDays: Int = 21,
    val cycleOffDays: Int = 7,
    val timeDoses: Map<LocalTime, Double> = emptyMap(),
    val taperSteps: List<TaperStep> = emptyList(),
    val maxDailyDoses: Int? = null,
    val instructions: String = "",
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate? = null,
    val stock: String = "",
    val unitsPerBox: String = "",
    val boxPrice: String = "",
    val lowStockDays: Int = 7,
    val colorIndex: Int = 0,
    val icon: PillIcon = PillIcon.AUTO,
    val notes: String = "",
    val active: Boolean = true,
    val createdAt: Instant? = null,
) {
    val isAsNeeded: Boolean get() = scheduleType == ScheduleType.AS_NEEDED
    val nameError: Boolean get() = name.isBlank()
    val doseError: Boolean get() = dose <= 0.0
    val daysError: Boolean get() = scheduleType == ScheduleType.DAILY && Days.count(daysMask) == 0
    val timesError: Boolean get() = !isAsNeeded && times.isEmpty()
    val dateError: Boolean get() = endDate != null && endDate.isBefore(startDate)
    val isValid: Boolean get() = !nameError && !doseError && !daysError && !timesError && !dateError

    /** Paso del botón +/− según la presentación. */
    val doseStep: Double
        get() =
            when (form) {
                MedForm.DROPS -> 1.0
                MedForm.SYRUP -> 2.5
                else -> 0.5
            }
}

class MedicationEditorViewModel(
    private val container: AppContainer,
    val medicationId: Long,
    /** Tratamiento al que se suma un medicamento nuevo (0 = ninguno). */
    private val planId: Long = 0L,
) : ViewModel() {
    var form by mutableStateOf(MedicationForm(colorIndex = (0..7).random()))
        private set
    var loaded by mutableStateOf(medicationId == 0L)
        private set
    var showErrors by mutableStateOf(false)
        private set

    /** Tratamiento al que pertenece: entonces su horario se edita allá, no aquí. */
    var plan by mutableStateOf<TreatmentPlan?>(null)
        private set

    val money: StateFlow<MoneyFormat> =
        container.settings.settings.map { MoneyFormat(it.currency) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, MoneyFormat(MoneyFormat.defaultCurrencyCode()))

    init {
        if (medicationId != 0L) {
            viewModelScope.launch {
                val med = container.treatment.medication(medicationId)
                val currency = container.settings.current().currency
                if (med != null) form = med.toForm(MoneyFormat(currency))
                plan = med?.planId?.let { container.treatment.plan(it) }
                loaded = true
            }
        }
    }

    fun update(transform: (MedicationForm) -> MedicationForm) {
        form = transform(form)
    }

    fun applyFrequency(timesPerDay: Int) {
        val anchor = form.times.minOrNull() ?: LocalTime.of(8, 0)
        val step = 24 * 60 / timesPerDay
        val times = (0 until timesPerDay).map { anchor.plusMinutes((it * step).toLong()) }.distinct().sorted()
        update { it.copy(times = times, timeDoses = it.timeDoses.filterKeys { t -> t in times }) }
    }

    /** Agrega o reemplaza un horario; [amount] distinto de la dosis habitual queda como dosis de ese horario. */
    fun setTime(index: Int, time: LocalTime, amount: Double) {
        update { f ->
            val list = f.times.toMutableList()
            val old = list.getOrNull(index)
            if (index >= 0 && index < list.size) list[index] = time else list += time
            val doses = f.timeDoses.toMutableMap()
            old?.let { doses.remove(it) }
            if (kotlin.math.abs(amount - f.dose) > 1e-9) doses[time] = amount else doses.remove(time)
            val times = list.distinct().sorted()
            f.copy(times = times, timeDoses = doses.filterKeys { it in times })
        }
    }

    fun removeTime(index: Int) {
        update { f ->
            val removed = f.times.getOrNull(index)
            f.copy(times = f.times.filterIndexed { i, _ -> i != index }, timeDoses = f.timeDoses - setOfNotNull(removed))
        }
    }

    fun addTaperStep(date: LocalDate) {
        update { f ->
            val last = f.taperSteps.lastOrNull()?.amount ?: f.dose
            val amount = (last - f.doseStep).coerceAtLeast(f.doseStep)
            f.copy(taperSteps = (f.taperSteps.filter { it.from != date } + TaperStep(date, amount)).sortedBy { it.from })
        }
    }

    fun changeTaperStep(index: Int, amount: Double) {
        update { f -> f.copy(taperSteps = f.taperSteps.mapIndexed { i, s -> if (i == index) s.copy(amount = amount.coerceAtLeast(0.25)) else s }) }
    }

    fun removeTaperStep(index: Int) {
        update { f -> f.copy(taperSteps = f.taperSteps.filterIndexed { i, _ -> i != index }) }
    }

    fun save(onSaved: () -> Unit) {
        if (!form.isValid) {
            showErrors = true
            return
        }
        viewModelScope.launch {
            val currency = container.settings.current().currency
            val profile = container.settings.current().activeProfileId
            val existing = if (medicationId != 0L) container.treatment.medication(medicationId) else null
            val plan = if (existing != null) existing.planId else planId.takeIf { it != 0L }
            container.treatment.saveMedication(
                form.toMedication(medicationId, existing?.profileId ?: profile, MoneyFormat(currency)).copy(planId = plan),
            )
            onSaved()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        if (medicationId == 0L) return
        viewModelScope.launch {
            container.treatment.deleteMedication(medicationId)
            onDeleted()
        }
    }
}

private fun Medication.toForm(money: MoneyFormat) =
    MedicationForm(
        name = name,
        strength = strength,
        form = form,
        dose = doseAmount,
        scheduleType = scheduleType,
        times = times.sorted(),
        daysMask = daysMask,
        intervalDays = intervalDays,
        cycleOnDays = cycleOnDays,
        cycleOffDays = cycleOffDays,
        timeDoses = timeDoses,
        taperSteps = taperSteps,
        maxDailyDoses = maxDailyDoses,
        instructions = instructions,
        startDate = startDate,
        endDate = endDate,
        stock = stockInput(stock),
        unitsPerBox = unitsPerBox?.toString().orEmpty(),
        boxPrice = money.toInput(boxPrice),
        lowStockDays = lowStockDays,
        colorIndex = colorIndex,
        icon = icon,
        notes = notes,
        active = active,
        createdAt = createdAt,
    )

/** Stock como número editable ("12", "12,5"). */
private fun stockInput(stock: Double): String {
    val rounded = Math.round(stock * 100) / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString().replace('.', ',')
}

private fun MedicationForm.toMedication(id: Long, profileId: Long, money: MoneyFormat): Medication {
    val asNeeded = scheduleType == ScheduleType.AS_NEEDED
    return Medication(
        id = id,
        name = name.trim(),
        strength = strength.trim(),
        form = form,
        doseAmount = dose,
        times = if (asNeeded) emptyList() else times.distinct().sorted(),
        daysMask = daysMask,
        instructions = instructions.trim(),
        startDate = startDate,
        endDate = endDate,
        stock = Quantities.parse(stock)?.coerceAtLeast(0.0) ?: 0.0,
        unitsPerBox = unitsPerBox.filter { it.isDigit() }.toIntOrNull()?.takeIf { it > 0 },
        boxPrice = money.parse(boxPrice),
        lowStockDays = lowStockDays,
        colorIndex = colorIndex,
        icon = icon,
        notes = notes.trim(),
        active = active,
        createdAt = createdAt ?: Instant.now(),
        profileId = profileId,
        scheduleType = scheduleType,
        intervalDays = intervalDays.coerceIn(1, 365),
        cycleOnDays = cycleOnDays.coerceIn(1, 365),
        cycleOffDays = cycleOffDays.coerceIn(0, 365),
        timeDoses = if (asNeeded) emptyMap() else timeDoses.filterKeys { it in times },
        taperSteps = if (asNeeded) emptyList() else taperSteps,
        maxDailyDoses = if (asNeeded) maxDailyDoses else null,
    )
}
