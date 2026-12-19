package com.dosana.app.ui.plans

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.Medication
import com.dosana.app.domain.CommonMeds
import com.dosana.app.domain.Dates
import com.dosana.app.domain.DoseStage
import com.dosana.app.domain.MedDraft
import com.dosana.app.domain.PlanDrafts
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.displayName
import com.dosana.app.domain.label
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.FitText
import com.dosana.app.ui.components.PillBadge
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * Asistente para copiar una receta: paso 1, los remedios uno por uno con preguntas simples;
 * paso 2, revisar en frases y guardar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanWizardScreen(
    planId: Long,
    openNewMed: Boolean,
    openMedId: Long,
    onClose: () -> Unit,
    onMoreOptions: (Long) -> Unit,
) {
    val container = appContainer()
    val vm: PlanWizardViewModel =
        viewModel(key = "plan_wizard_${planId}_${openNewMed}_$openMedId") { PlanWizardViewModel(container, planId, openNewMed, openMedId) }
    val step = vm.step

    val back = {
        when (step) {
            WizardStep.MED_FORM -> if (vm.items.isEmpty() && !vm.isEditing) onClose() else vm.cancelDraft()
            WizardStep.REVIEW -> vm.backToMeds()
            WizardStep.MEDS -> onClose()
        }
    }
    BackHandler(onBack = back)

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                stringResource(if (vm.isEditing) R.string.wiz_title_edit else R.string.wiz_title_new),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(R.string.wiz_step, if (step == WizardStep.REVIEW) 2 else 1, 2),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = back) {
                            if (step == WizardStep.MEDS) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.action_cancel))
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back))
                            }
                        }
                    },
                )
                LinearProgressIndicator(
                    progress = { if (step == WizardStep.REVIEW) 1f else 0.5f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    when (step) {
                        WizardStep.MED_FORM -> {
                            Button(onClick = vm::saveDraft, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                FitText(stringResource(R.string.wiz_save_med))
                            }
                        }
                        WizardStep.MEDS -> {
                            if (vm.items.isEmpty()) {
                                Text(
                                    stringResource(R.string.wiz_need_one),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                )
                            }
                            Button(onClick = vm::review, enabled = vm.items.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                FitText(stringResource(R.string.wiz_review))
                            }
                        }
                        WizardStep.REVIEW -> {
                            Button(onClick = { vm.save(onClose) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                FitText(stringResource(R.string.wiz_save_plan))
                            }
                        }
                    }
                }
            }
        },
    ) { inner ->
        if (!vm.loaded) return@Scaffold
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (step) {
                WizardStep.MEDS -> MedsStep(vm)
                WizardStep.MED_FORM -> vm.editingDraft?.let { MedQuestions(vm, it, onMoreOptions) }
                WizardStep.REVIEW -> ReviewStep(vm, onClose)
            }
        }
    }
}

// ---------- Paso 1: lista de remedios ----------

@Composable
private fun MedsStep(vm: PlanWizardViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.wiz_meds_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.wiz_meds_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        vm.items.forEach { item ->
            val med = vm.preview(item) ?: return@forEach
            MedSummaryCard(
                med = med,
                note = if (item.draft == null) stringResource(R.string.wiz_keep_schedule) else null,
                onEdit = { vm.edit(item.key) },
                onRemove = { vm.remove(item.key) },
            )
            Spacer(Modifier.height(10.dp))
        }
        OutlinedButton(onClick = vm::addMed, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            FitText(stringResource(if (vm.items.isEmpty()) R.string.wiz_add_first else R.string.wiz_add_another))
        }
    }
}

@Composable
private fun MedSummaryCard(
    med: Medication,
    note: String?,
    onEdit: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(med.displayName(), style = MaterialTheme.typography.titleMedium)
                Text(PlanDrafts.summary(med), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.wiz_change), maxLines = 1)
                    }
                    if (onRemove != null) {
                        TextButton(onClick = onRemove) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.wiz_remove), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

// ---------- Formulario de un remedio ----------

private val formChoices = listOf(MedForm.TABLET, MedForm.CAPSULE, MedForm.INHALER, MedForm.DROPS, MedForm.SYRUP, MedForm.OTHER)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedQuestions(
    vm: PlanWizardViewModel,
    d: MedDraft,
    onMoreOptions: (Long) -> Unit,
) {
    val existingId = vm.items.firstOrNull { it.key == vm.editingKey }?.existing?.id
    var editingTime by remember { mutableStateOf<Int?>(null) }
    var pickingStart by remember { mutableStateOf(false) }
    var customDays by remember(vm.editingKey) { mutableStateOf(d.durationDays != null && d.durationDays !in PlanDrafts.durations) }
    val step = if (d.form == MedForm.SYRUP) 2.5 else if (d.form == MedForm.TABLET) 0.5 else 1.0

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        // 1. ¿Qué remedio es?
        Question(stringResource(R.string.wiz_q_name)) {
            val common = remember(d.name) { CommonMeds.search(d.name) }
            val mine = remember(d.name, vm.registered) {
                if (d.name.length < 2 || existingId != null) emptyList() else vm.registered.filter { it.name.contains(d.name.trim(), ignoreCase = true) }.take(3)
            }
            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = expanded && (mine.isNotEmpty() || common.isNotEmpty()), onExpandedChange = { expanded = it }) {
                OutlinedTextField(
                    value = d.name,
                    onValueChange = { v ->
                        vm.updateDraft { it.copy(name = v) }
                        expanded = true
                    },
                    label = { Text(stringResource(R.string.wiz_f_name)) },
                    singleLine = true,
                    isError = vm.showErrors && d.name.isBlank(),
                    supportingText = if (vm.showErrors && d.name.isBlank()) ({ Text(stringResource(R.string.wiz_name_error)) }) else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                )
                ExposedDropdownMenu(expanded = expanded && (mine.isNotEmpty() || common.isNotEmpty()), onDismissRequest = { expanded = false }) {
                    mine.forEach { med ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(med.displayName())
                                    Text(stringResource(R.string.wiz_registered), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            },
                            onClick = {
                                expanded = false
                                vm.linkExisting(med)
                            },
                        )
                    }
                    common.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.name()) },
                            onClick = {
                                expanded = false
                                vm.updateDraft { it.copy(name = c.name(), form = c.form, strength = it.strength.ifBlank { c.strengthLabels().firstOrNull().orEmpty() }) }
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = d.strength,
                onValueChange = { v -> vm.updateDraft { it.copy(strength = v) } },
                label = { Text(stringResource(R.string.wiz_f_strength)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // 2. ¿Cómo viene?
        Question(stringResource(R.string.wiz_q_form)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                formChoices.forEach { form ->
                    FilterChip(
                        selected = d.form == form,
                        onClick = { vm.updateDraft { it.copy(form = form) } },
                        label = { Text(if (form == MedForm.INHALER) stringResource(R.string.wiz_form_spray) else form.label(), maxLines = 1) },
                        leadingIcon = { PillBadge(colorIndex = 0, form = form, size = 20.dp) },
                    )
                }
            }
        }

        // 3. ¿La cantidad cambia con los días?
        Question(stringResource(R.string.wiz_q_changes), hint = stringResource(R.string.wiz_changes_hint)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !d.tapering, onClick = { vm.updateDraft { it.copy(tapering = false) } }, label = { Text(stringResource(R.string.wiz_no), maxLines = 1) })
                FilterChip(
                    selected = d.tapering,
                    onClick = {
                        vm.updateDraft {
                            it.copy(
                                tapering = true,
                                stages = it.stages.ifEmpty { listOf(DoseStage(it.amount.coerceAtLeast(1.0) + 2, 3), DoseStage(it.amount.coerceAtLeast(1.0) + 1, 3), DoseStage(it.amount.coerceAtLeast(1.0), 3)) },
                            )
                        }
                    },
                    label = { Text(stringResource(R.string.wiz_yes), maxLines = 1) },
                )
            }
        }

        if (d.tapering) {
            // Tramos como frases: "Tomar 3 durante 3 días", "luego 2 durante 3 días"…
            Question(stringResource(R.string.wiz_q_stages)) {
                d.stages.forEachIndexed { i, stage ->
                    StageRow(
                        first = i == 0,
                        stage = stage,
                        form = d.form,
                        step = step,
                        onChange = { s -> vm.updateDraft { it.copy(stages = it.stages.mapIndexed { j, old -> if (j == i) s else old }) } },
                        onRemove = if (d.stages.size > 1) ({ vm.updateDraft { it.copy(stages = it.stages.filterIndexed { j, _ -> j != i }) } }) else null,
                    )
                    if (i < d.stages.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        vm.updateDraft { it.copy(stages = it.stages + (it.stages.lastOrNull()?.let { last -> last.copy(amount = (last.amount - 1).coerceAtLeast(step)) } ?: DoseStage(1.0, 3))) }
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.wiz_add_stage), maxLines = 1)
                    }
                    val first = d.stages.firstOrNull()
                    if (first != null && first.amount > 1) {
                        TextButton(onClick = { vm.updateDraft { it.copy(stages = PlanDrafts.stepDown(first.amount, first.days)) } }) {
                            Text(stringResource(R.string.wiz_step_down, Dates.dayCount(first.days)), maxLines = 1)
                        }
                    }
                }
                EndLine(d)
            }
        } else {
            Question(stringResource(R.string.wiz_q_amount)) {
                AmountStepper(
                    text = Quantities.withUnit(d.amount, d.form),
                    onMinus = { vm.updateDraft { it.copy(amount = (it.amount - step).coerceAtLeast(step.coerceAtMost(0.5))) } },
                    onPlus = { vm.updateDraft { it.copy(amount = it.amount + step) } },
                )
            }
            Question(stringResource(R.string.wiz_q_duration)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlanDrafts.durations.forEach { days ->
                        FilterChip(
                            selected = !customDays && d.durationDays == days,
                            onClick = {
                                customDays = false
                                vm.updateDraft { it.copy(durationDays = days) }
                            },
                            label = { Text(durationLabel(days), maxLines = 1) },
                        )
                    }
                    FilterChip(
                        selected = customDays,
                        onClick = {
                            customDays = true
                            vm.updateDraft { it.copy(durationDays = it.durationDays ?: 7) }
                        },
                        label = { Text(stringResource(R.string.wiz_dur_other), maxLines = 1) },
                    )
                }
                if (customDays) {
                    Spacer(Modifier.height(8.dp))
                    AmountStepper(
                        text = Dates.dayCount(d.durationDays ?: 7),
                        onMinus = { vm.updateDraft { it.copy(durationDays = ((it.durationDays ?: 7) - 1).coerceAtLeast(1)) } },
                        onPlus = { vm.updateDraft { it.copy(durationDays = (it.durationDays ?: 7) + 1) } },
                    )
                }
                EndLine(d)
            }
        }

        // ¿Cuántas veces al día? y ¿A qué hora?
        Question(stringResource(R.string.wiz_q_times)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to R.string.wiz_times_1, 2 to R.string.wiz_times_2, 3 to R.string.wiz_times_3, 4 to R.string.wiz_times_4).forEach { (n, label) ->
                    FilterChip(
                        selected = d.timesPerDay == n,
                        onClick = { vm.updateDraft { it.copy(times = if (n == 1) listOf(it.times.firstOrNull() ?: LocalTime.of(8, 0)) else PlanDrafts.timesFrom(it.times.firstOrNull() ?: LocalTime.of(8, 0), n)) } },
                        label = { Text(stringResource(label), maxLines = 1) },
                    )
                }
            }
        }
        Question(stringResource(R.string.wiz_q_at), hint = stringResource(R.string.wiz_at_hint)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                d.times.forEachIndexed { i, time ->
                    FilterChip(
                        selected = true,
                        onClick = { editingTime = i },
                        label = { Text(Dates.time(time), style = MaterialTheme.typography.titleMedium, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
            }
        }

        // ¿Desde cuándo?
        Question(stringResource(R.string.wiz_q_start)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (d.startDate == LocalDate.now()) stringResource(R.string.wiz_start_today) else stringResource(R.string.wiz_start_on, Dates.long(d.startDate)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { pickingStart = true }) { Text(stringResource(R.string.wiz_change), maxLines = 1) }
            }
        }

        // Indicación
        Question(stringResource(R.string.wiz_q_note)) {
            OutlinedTextField(
                value = d.instructions,
                onValueChange = { v -> vm.updateDraft { it.copy(instructions = v) } },
                placeholder = { Text(stringResource(R.string.wiz_note_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (existingId != null) {
            TextButton(onClick = { onMoreOptions(existingId) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.wiz_more_options), maxLines = 2, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    editingTime?.let { index ->
        val initial = d.times.getOrNull(index) ?: LocalTime.of(8, 0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { editingTime = null },
            title = { Text(stringResource(R.string.wiz_q_at)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(state = state) } },
            confirmButton = {
                TextButton(onClick = {
                    val picked = LocalTime.of(state.hour, state.minute)
                    // Cambiar la primera hora reparte las demás; cambiar otra solo cambia esa.
                    vm.updateDraft {
                        if (index == 0 && it.times.size > 1) {
                            it.copy(times = PlanDrafts.timesFrom(picked, it.times.size))
                        } else {
                            it.copy(times = it.times.mapIndexed { j, t -> if (j == index) picked else t }.distinct().sorted())
                        }
                    }
                    editingTime = null
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { editingTime = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    if (pickingStart) {
        DateDialog(d.startDate, onDismiss = { pickingStart = false }) { date ->
            vm.updateDraft { it.copy(startDate = date) }
            pickingStart = false
        }
    }
}

@Composable
private fun durationLabel(days: Int?): String =
    when (days) {
        null -> stringResource(R.string.wiz_dur_none)
        30 -> stringResource(R.string.wiz_dur_month)
        90 -> stringResource(R.string.wiz_dur_3months)
        else -> pluralStringResource(R.plurals.wiz_dur_days, days, days)
    }

@Composable
private fun EndLine(d: MedDraft) {
    val end = d.endDate
    Spacer(Modifier.height(8.dp))
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (end != null) stringResource(R.string.wiz_ends_on, Dates.long(end)) else stringResource(R.string.wiz_no_end),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun StageRow(
    first: Boolean,
    stage: DoseStage,
    form: MedForm,
    step: Double,
    onChange: (DoseStage) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (first) R.string.wiz_stage_first else R.string.wiz_stage_then),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (onRemove != null) {
                IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, stringResource(R.string.wiz_remove)) }
            }
        }
        AmountStepper(
            text = Quantities.withUnit(stage.amount, form),
            onMinus = { onChange(stage.copy(amount = (stage.amount - step).coerceAtLeast(step.coerceAtMost(0.5)))) },
            onPlus = { onChange(stage.copy(amount = stage.amount + step)) },
        )
        Text(stringResource(R.string.wiz_stage_for), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AmountStepper(
            text = Dates.dayCount(stage.days),
            onMinus = { onChange(stage.copy(days = (stage.days - 1).coerceAtLeast(1))) },
            onPlus = { onChange(stage.copy(days = stage.days + 1)) },
        )
    }
}

@Composable
private fun AmountStepper(
    text: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        FilledTonalIconButton(onClick = onMinus, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Remove, stringResource(R.string.editor_less)) }
        FitText(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        FilledTonalIconButton(onClick = onPlus, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Add, stringResource(R.string.editor_more)) }
    }
}

@Composable
private fun Question(
    title: String,
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

// ---------- Paso 2: revisar y guardar ----------

@Composable
private fun ReviewStep(
    vm: PlanWizardViewModel,
    onClose: () -> Unit,
) {
    var pickingDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.wiz_review_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.wiz_review_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = vm.name,
            onValueChange = { vm.name = it },
            label = { Text(stringResource(R.string.wiz_f_plan_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = vm.doctor,
            onValueChange = { vm.doctor = it },
            label = { Text(stringResource(R.string.plans_field_doctor)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.plans_field_start, Dates.full(vm.startDate)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(20.dp))
        vm.items.forEach { item ->
            val med = vm.preview(item) ?: return@forEach
            MedSummaryCard(med = med, note = null, onEdit = { vm.edit(item.key) }, onRemove = null)
            Spacer(Modifier.height(10.dp))
        }
        if (vm.isEditing) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.wiz_delete_plan), color = MaterialTheme.colorScheme.error, maxLines = 1)
            }
        }
    }

    if (pickingDate) {
        DateDialog(vm.startDate, onDismiss = { pickingDate = false }) { date ->
            vm.changeStart(date)
            pickingDate = false
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.plans_delete_title)) },
            text = { Text(stringResource(R.string.plans_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(onClose)
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            initialDisplayMode = DisplayMode.Picker,
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) { DatePicker(state = state) }
}
