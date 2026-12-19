package com.dosana.app.ui.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.TreatmentPlan
import com.dosana.app.domain.Dates
import com.dosana.app.domain.PlanMedProgress
import com.dosana.app.domain.PlanMedState
import com.dosana.app.domain.PlanProgress
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.displayName
import com.dosana.app.domain.frequencyText
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.EmptyState
import com.dosana.app.ui.components.PillBadge
import com.dosana.app.ui.components.ProgressBar
import com.dosana.app.ui.components.ScreenHeader
import com.dosana.app.ui.components.SectionTitle
import com.dosana.app.ui.components.StatusPill
import com.dosana.app.ui.profiles.ProfileSwitcherButton
import com.dosana.app.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import androidx.compose.foundation.text.KeyboardOptions

/** Pestaña Tratamientos: recetas que agrupan medicamentos, con su avance y fecha de término. */
@Composable
fun PlansScreen(
    onAddMedication: (planId: Long) -> Unit,
    onEditMedication: (Long) -> Unit,
) {
    val container = appContainer()
    val vm: PlansViewModel = viewModel { PlansViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    // null = cerrada; id 0 = tratamiento nuevo.
    var editing by remember { mutableStateOf<TreatmentPlan?>(null) }
    val newPlan = { editing = TreatmentPlan(profileId = state.profileId, name = "", startDate = state.today) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = newPlan,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.plans_add), maxLines = 1) },
            )
        },
    ) { inner ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                ScreenHeader(title = stringResource(R.string.plans_title), subtitle = stringResource(R.string.plans_subtitle)) { ProfileSwitcherButton() }
            }
            if (!state.loading && state.plans.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = stringResource(R.string.plans_empty_title),
                        message = stringResource(R.string.plans_empty_body),
                        action = { Button(onClick = newPlan) { Text(stringResource(R.string.plans_add)) } },
                    )
                }
                return@LazyColumn
            }
            val (current, finished) = state.plans.partition { !it.finished }
            items(current, key = { it.plan.id }) { progress ->
                PlanCard(
                    progress = progress,
                    onEdit = { editing = progress.plan },
                    onAddMedication = { onAddMedication(progress.plan.id) },
                    onOpenMedication = onEditMedication,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).animateItem(),
                )
            }
            if (finished.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.plans_finished_section), modifier = Modifier.padding(top = 12.dp)) }
                items(finished, key = { it.plan.id }) { progress ->
                    PlanCard(
                        progress = progress,
                        onEdit = { editing = progress.plan },
                        onAddMedication = { onAddMedication(progress.plan.id) },
                        onOpenMedication = onEditMedication,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).animateItem(),
                    )
                }
            }
        }
    }

    editing?.let { plan ->
        PlanSheet(
            plan = plan,
            medications = state.medications,
            plans = state.plans.map { it.plan },
            onDismiss = { editing = null },
            onSave = { saved, ids ->
                vm.save(saved, ids)
                editing = null
            },
            onDelete = {
                vm.delete(plan.id)
                editing = null
            },
        )
    }
}

@Composable
private fun PlanCard(
    progress: PlanProgress,
    onEdit: () -> Unit,
    onAddMedication: () -> Unit,
    onOpenMedication: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = progress.plan
    val status = AppTheme.status
    val accent = if (progress.finished) status.success else MaterialTheme.colorScheme.primary
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(plan.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val sub =
                        buildList {
                            if (plan.doctorName.isNotBlank()) add(plan.doctorName)
                            add(stringResource(R.string.plans_since, Dates.short(plan.startDate)))
                        }.joinToString(" · ")
                    Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (progress.finished) {
                    StatusPill(
                        stringResource(R.string.plans_done),
                        status.successContainer,
                        status.onSuccessContainer,
                        icon = Icons.Rounded.CheckCircle,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            val headline =
                when {
                    progress.day == 0 -> stringResource(R.string.plans_starts_on, Dates.short(progress.meds.minOfOrNull { it.medication.startDate } ?: plan.startDate))
                    progress.finished -> stringResource(R.string.plans_finished_on, Dates.short(progress.endDate!!))
                    progress.totalDays != null ->
                        stringResource(R.string.plans_day_of, progress.day, progress.totalDays) + " · " +
                            stringResource(R.string.plans_ends, Dates.short(progress.endDate!!))
                    progress.meds.isEmpty() -> stringResource(R.string.plans_day, progress.day)
                    else -> stringResource(R.string.plans_day, progress.day) + " · " + stringResource(R.string.plans_permanent)
                }
            Text(headline, style = MaterialTheme.typography.labelLarge, color = accent)
            progress.fraction?.let { fraction ->
                Spacer(Modifier.height(6.dp))
                ProgressBar(fraction = fraction.coerceAtLeast(0.02f), color = accent)
            }
            if (plan.notes.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(plan.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            if (progress.meds.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.plans_no_meds), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            progress.meds.forEach { med -> MedRow(med, onClick = { onOpenMedication(med.medication.id) }) }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onAddMedication) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.plans_add_med), maxLines = 1)
                }
                OutlinedButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.plans_edit), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MedRow(
    progress: PlanMedProgress,
    onClick: () -> Unit,
) {
    val med = progress.medication
    val status = AppTheme.status
    val (text, color: Color) =
        when (progress.state) {
            PlanMedState.ONGOING -> {
                val left = progress.daysLeft ?: 0
                pluralStringResource(R.plurals.plans_med_left, left, left) to (if (left <= 2) status.warning else MaterialTheme.colorScheme.primary)
            }
            PlanMedState.PERMANENT -> stringResource(R.string.plans_med_permanent) to MaterialTheme.colorScheme.onSurfaceVariant
            PlanMedState.UPCOMING -> {
                val days = progress.startsIn ?: 0
                pluralStringResource(R.plurals.plans_med_starts_in, days, days) to MaterialTheme.colorScheme.onSurfaceVariant
            }
            PlanMedState.FINISHED -> stringResource(R.string.plans_med_finished) to status.success
            PlanMedState.PAUSED -> stringResource(R.string.plans_med_paused) to MaterialTheme.colorScheme.outline
        }
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(med.displayName(), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val active = progress.state == PlanMedState.ONGOING || progress.state == PlanMedState.PERMANENT
            val detail =
                buildString {
                    if (active) {
                        append(stringResource(R.string.plans_med_dose_now, Quantities.withUnit(progress.currentAmount, med.form)))
                        append(" · ").append(med.frequencyText())
                        progress.nextStep?.let { step ->
                            append(" · ")
                            append(stringResource(R.string.plans_med_next_step, Dates.short(step.from), Quantities.withUnit(step.amount, med.form)))
                        }
                    } else {
                        append(med.frequencyText())
                    }
                }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text, style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanSheet(
    plan: TreatmentPlan,
    medications: List<Medication>,
    plans: List<TreatmentPlan>,
    onDismiss: () -> Unit,
    onSave: (TreatmentPlan, Set<Long>) -> Unit,
    onDelete: () -> Unit,
) {
    var name by rememberSaveable(plan.id) { mutableStateOf(plan.name) }
    var doctor by rememberSaveable(plan.id) { mutableStateOf(plan.doctorName) }
    var notes by rememberSaveable(plan.id) { mutableStateOf(plan.notes) }
    var start by rememberSaveable(plan.id) { mutableStateOf(plan.startDate.toEpochDay()) }
    var selected by rememberSaveable(plan.id) {
        mutableStateOf(medications.filter { plan.id != 0L && it.planId == plan.id }.map { it.id }.toLongArray())
    }
    var showErrors by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val planNames = plans.associate { it.id to it.name }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                stringResource(if (plan.id == 0L) R.string.plans_sheet_new else R.string.plans_sheet_edit),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.plans_field_name)) },
                singleLine = true,
                isError = showErrors && name.isBlank(),
                supportingText = if (showErrors && name.isBlank()) ({ Text(stringResource(R.string.plans_name_required)) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = doctor,
                onValueChange = { doctor = it },
                label = { Text(stringResource(R.string.plans_field_doctor)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.plans_field_start, Dates.full(LocalDate.ofEpochDay(start))), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.plans_field_notes)) },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.plans_meds_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.plans_meds_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            medications.forEach { med ->
                val checked = med.id in selected
                val toggle = { selected = if (checked) (selected.toList() - med.id).toLongArray() else selected + med.id }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = toggle).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = { toggle() })
                    Spacer(Modifier.width(4.dp))
                    PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(med.displayName(), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val other = med.planId?.takeIf { it != plan.id }?.let { planNames[it] }
                        if (other != null) {
                            Text(
                                stringResource(R.string.plans_in_other, other),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (name.isBlank()) {
                        showErrors = true
                    } else {
                        onSave(
                            plan.copy(name = name, doctorName = doctor, notes = notes, startDate = LocalDate.ofEpochDay(start)),
                            selected.toSet(),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.action_save)) }
            if (plan.id != 0L) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (picking) {
        val state =
            rememberDatePickerState(
                initialSelectedDateMillis = LocalDate.ofEpochDay(start).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                initialDisplayMode = DisplayMode.Picker,
            )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { start = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    picking = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state = state) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.plans_delete_title)) },
            text = { Text(stringResource(R.string.plans_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
