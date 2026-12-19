package com.dosana.app.ui.plans

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosana.app.AppContainer
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.data.db.TreatmentPlan
import com.dosana.app.domain.PlanDrafts
import com.dosana.app.domain.MedDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Un remedio del asistente. [existing] es el medicamento guardado (al editar o al elegir uno ya
 * registrado); [draft] es lo que se edita con las preguntas simples. Si [draft] es null, el
 * medicamento se suma tal cual, con su horario actual.
 */
data class WizardItem(
    val key: Long,
    val existing: Medication? = null,
    val draft: MedDraft? = null,
    /** El borrador cambió respecto del guardado (solo entonces se sobrescribe su horario). */
    val dirty: Boolean = false,
)

enum class WizardStep { MEDS, MED_FORM, REVIEW }

class PlanWizardViewModel(
    private val container: AppContainer,
    val planId: Long,
    openNewMed: Boolean,
    openMedId: Long,
) : ViewModel() {
    private val treatment = container.treatment
    private var nextKey = 1L

    var loaded by mutableStateOf(planId == 0L)
        private set
    var step by mutableStateOf(WizardStep.MEDS)
        private set
    var items by mutableStateOf(emptyList<WizardItem>())
        private set

    /** Remedio abierto en el formulario (key 0 = nuevo). */
    var editingKey by mutableStateOf(0L)
        private set
    var editingDraft by mutableStateOf<MedDraft?>(null)
        private set
    var showErrors by mutableStateOf(false)
        private set

    var name by mutableStateOf("")
    var doctor by mutableStateOf("")
    var startDate by mutableStateOf(LocalDate.now(container.clock()))
        private set

    /** Medicamentos del perfil que aún no están en este tratamiento, para sugerirlos. */
    var registered by mutableStateOf(emptyList<Medication>())
        private set
    private var plan: TreatmentPlan? = null
    private var saving = false

    init {
        viewModelScope.launch {
            val profile = container.settings.current().activeProfileId
            val meds = treatment.observeMedications(profile).first()
            val existing = if (planId != 0L) treatment.plan(planId) else null
            plan = existing
            if (existing != null) {
                name = existing.name
                doctor = existing.doctorName
                startDate = existing.startDate
                items = meds.filter { it.planId == planId }.map { med -> WizardItem(nextKey++, med, if (isSimple(med)) MedDraft.from(med) else null) }
            } else {
                name = defaultName(startDate)
            }
            registered = meds.filter { it.planId != planId || planId == 0L }
            loaded = true
            when {
                openMedId != 0L -> items.firstOrNull { it.existing?.id == openMedId }?.let { edit(it.key) }
                openNewMed || (planId == 0L && items.isEmpty()) -> addMed()
            }
        }
    }

    val isEditing: Boolean get() = planId != 0L

    fun defaultName(date: LocalDate) = PlanDrafts.defaultName(date)

    fun addMed() {
        editingKey = 0L
        editingDraft = MedDraft(startDate = startDate)
        showErrors = false
        step = WizardStep.MED_FORM
    }

    fun edit(key: Long) {
        val item = items.firstOrNull { it.key == key } ?: return
        editingKey = key
        editingDraft = item.draft ?: item.existing?.let(MedDraft::from)
        showErrors = false
        step = WizardStep.MED_FORM
    }

    fun updateDraft(transform: (MedDraft) -> MedDraft) {
        editingDraft = editingDraft?.let(transform)
    }

    /** Eligió un remedio ya registrado: se suma con su horario actual. */
    fun linkExisting(med: Medication) {
        if (items.any { it.existing?.id == med.id }) {
            step = WizardStep.MEDS
            return
        }
        items = items + WizardItem(nextKey++, med, if (isSimple(med)) MedDraft.from(med) else null)
        editingDraft = null
        step = WizardStep.MEDS
    }

    fun saveDraft() {
        val draft = editingDraft ?: return
        if (!draft.isValid) {
            showErrors = true
            return
        }
        items =
            if (editingKey == 0L) {
                items + WizardItem(nextKey++, draft = draft, dirty = true)
            } else {
                items.map { if (it.key == editingKey) it.copy(draft = draft, dirty = true) else it }
            }
        editingDraft = null
        step = WizardStep.MEDS
    }

    fun cancelDraft() {
        editingDraft = null
        step = WizardStep.MEDS
    }

    fun remove(key: Long) {
        items = items.filterNot { it.key == key }
    }

    fun review() {
        if (items.isNotEmpty()) step = WizardStep.REVIEW
    }

    fun backToMeds() {
        step = WizardStep.MEDS
    }

    fun changeStart(date: LocalDate) {
        if (name == defaultName(startDate)) name = defaultName(date)
        // Los remedios nuevos que empezaban con el tratamiento se corren a la nueva fecha.
        items = items.map { item -> if (item.existing == null && item.draft?.startDate == startDate) item.copy(draft = item.draft.copy(startDate = date)) else item }
        startDate = date
    }

    /** Medicamento como quedará, para mostrar su resumen. */
    fun preview(item: WizardItem): Medication? {
        val draft = item.draft
        return when {
            draft != null && (item.dirty || item.existing == null) -> draft.toMedication(1, null, item.existing?.colorIndex ?: 0, item.existing)
            else -> item.existing
        }
    }

    fun save(onDone: () -> Unit) {
        if (saving || items.isEmpty()) return
        saving = true
        viewModelScope.launch {
            val profile = plan?.profileId ?: container.settings.current().activeProfileId
            val ids = mutableSetOf<Long>()
            items.forEachIndexed { index, item ->
                val draft = item.draft
                val id =
                    when {
                        item.existing == null && draft != null ->
                            treatment.saveMedication(draft.toMedication(profile, null, colorFor(index)))
                        item.existing != null && draft != null && item.dirty ->
                            treatment.saveMedication(draft.toMedication(item.existing.profileId, item.existing.planId, item.existing.colorIndex, item.existing))
                        else -> item.existing?.id
                    }
                id?.let(ids::add)
            }
            val base = plan ?: TreatmentPlan(profileId = profile, name = "", startDate = startDate)
            treatment.savePlan(
                base.copy(name = name.ifBlank { defaultName(startDate) }, doctorName = doctor, startDate = startDate),
                ids,
            )
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        if (planId == 0L) return
        viewModelScope.launch {
            treatment.deletePlan(planId)
            onDone()
        }
    }

    private fun colorFor(index: Int) = (registered.size + index) % 8

    /** Solo los medicamentos diarios sin dosis por horario se editan con las preguntas simples. */
    private fun isSimple(med: Medication) =
        med.scheduleType == ScheduleType.DAILY && med.timeDoses.isEmpty() && med.daysMask == com.dosana.app.data.db.Days.ALL && med.times.isNotEmpty()
}
