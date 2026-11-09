package com.farmatrack.app.ui.medication

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.farmatrack.app.AppContainer
import com.farmatrack.app.data.db.Days
import com.farmatrack.app.data.db.MedForm
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.domain.MoneyFormat
import com.farmatrack.app.domain.Quantities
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
    val times: List<LocalTime> = listOf(LocalTime.of(8, 0)),
    val daysMask: Int = Days.ALL,
    val instructions: String = "",
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate? = null,
    val stock: String = "",
    val unitsPerBox: String = "",
    val boxPrice: String = "",
    val lowStockDays: Int = 7,
    val colorIndex: Int = 0,
    val notes: String = "",
    val active: Boolean = true,
    val createdAt: Instant? = null,
) {
    val nameError: Boolean get() = name.isBlank()
    val doseError: Boolean get() = dose <= 0.0
    val daysError: Boolean get() = Days.count(daysMask) == 0
    val dateError: Boolean get() = endDate != null && endDate.isBefore(startDate)
    val isValid: Boolean get() = !nameError && !doseError && !daysError && !dateError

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
) : ViewModel() {
    var form by mutableStateOf(MedicationForm(colorIndex = (0..7).random()))
        private set
    var loaded by mutableStateOf(medicationId == 0L)
        private set
    var showErrors by mutableStateOf(false)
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
        update { it.copy(times = times) }
    }

    fun save(onSaved: () -> Unit) {
        if (!form.isValid) {
            showErrors = true
            return
        }
        viewModelScope.launch {
            val currency = container.settings.current().currency
            container.treatment.saveMedication(form.toMedication(medicationId, MoneyFormat(currency)))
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
        times = times.sorted(),
        daysMask = daysMask,
        instructions = instructions,
        startDate = startDate,
        endDate = endDate,
        stock = stockInput(stock),
        unitsPerBox = unitsPerBox?.toString().orEmpty(),
        boxPrice = money.toInput(boxPrice),
        lowStockDays = lowStockDays,
        colorIndex = colorIndex,
        notes = notes,
        active = active,
        createdAt = createdAt,
    )

/** Stock como número editable ("12", "12,5"). */
private fun stockInput(stock: Double): String {
    val rounded = Math.round(stock * 100) / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString().replace('.', ',')
}

private fun MedicationForm.toMedication(id: Long, money: MoneyFormat) =
    Medication(
        id = id,
        name = name.trim(),
        strength = strength.trim(),
        form = form,
        doseAmount = dose,
        times = times.distinct().sorted(),
        daysMask = daysMask,
        instructions = instructions.trim(),
        startDate = startDate,
        endDate = endDate,
        stock = Quantities.parse(stock)?.coerceAtLeast(0.0) ?: 0.0,
        unitsPerBox = unitsPerBox.filter { it.isDigit() }.toIntOrNull()?.takeIf { it > 0 },
        boxPrice = money.parse(boxPrice),
        lowStockDays = lowStockDays,
        colorIndex = colorIndex,
        notes = notes.trim(),
        active = active,
        createdAt = createdAt ?: Instant.now(),
    )
