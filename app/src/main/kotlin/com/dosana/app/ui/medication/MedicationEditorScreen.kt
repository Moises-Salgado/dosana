package com.dosana.app.ui.medication

import com.dosana.app.domain.CommonMeds
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.data.db.Days
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.PillIcon
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.domain.Dates
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.label
import com.dosana.app.domain.unitPlural
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.FitText
import com.dosana.app.ui.components.PillBadge
import com.dosana.app.ui.components.PillGlyph
import com.dosana.app.ui.components.isDrawnShape
import com.dosana.app.ui.components.pillColor
import com.dosana.app.ui.components.resolve
import com.dosana.app.ui.components.selectablePillIcons
import com.dosana.app.ui.theme.AppTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationEditorScreen(
    medicationId: Long,
    onClose: () -> Unit,
    planId: Long = 0L,
    onOpenPlan: (planId: Long, medicationId: Long) -> Unit = { _, _ -> },
) {
    val container = appContainer()
    val vm: MedicationEditorViewModel = viewModel(key = "editor_${medicationId}_$planId") { MedicationEditorViewModel(container, medicationId, planId) }
    val f = vm.form
    val money by vm.money.collectAsStateWithLifecycle()
    val errors = vm.showErrors
    var timeDialog by remember { mutableStateOf<Int?>(null) } // índice a editar; -1 = nuevo
    var dateDialog by remember { mutableStateOf<String?>(null) } // "start" | "end" | "taper"
    var confirmDelete by remember { mutableStateOf(false) }
    // Al crear, las opciones menos usadas empiezan plegadas; al editar, todo a la vista.
    var advanced by rememberSaveable { mutableStateOf(medicationId != 0L) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (medicationId == 0L) R.string.editor_new else R.string.editor_edit)) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    if (medicationId != 0L) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.action_delete)) }
                    }
                },
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Button(
                    onClick = { vm.save(onClose) },
                    enabled = vm.loaded,
                    modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding().imePadding(),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (medicationId == 0L) R.string.editor_save_new else R.string.editor_save_changes))
                }
            }
        },
    ) { inner ->
        if (!vm.loaded) return@Scaffold
        Column(
            modifier = Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillBadge(colorIndex = f.colorIndex, form = f.form, icon = f.icon, size = 60.dp)
                Spacer(Modifier.width(16.dp))
                // Al escribir, sugiere medicamentos frecuentes; elegir uno completa la presentación y la concentración.
                val suggestions = remember(f.name) { CommonMeds.search(f.name) }
                var suggest by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = suggest && suggestions.isNotEmpty(),
                    onExpandedChange = { suggest = it },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = f.name,
                        onValueChange = { v ->
                            vm.update { it.copy(name = v) }
                            suggest = true
                        },
                        label = { Text(stringResource(R.string.editor_name)) },
                        placeholder = { Text(stringResource(R.string.editor_name_hint)) },
                        singleLine = true,
                        isError = errors && f.nameError,
                        supportingText = if (errors && f.nameError) ({ Text(stringResource(R.string.editor_name_error)) }) else null,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                    )
                    ExposedDropdownMenu(expanded = suggest && suggestions.isNotEmpty(), onDismissRequest = { suggest = false }) {
                        suggestions.forEach { med ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(med.name(), style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            med.form.label() + " · " + med.strengthLabels().joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = {
                                    vm.update {
                                        it.copy(name = med.name(), form = med.form, strength = it.strength.ifBlank { med.strengthLabels().first() })
                                    }
                                    suggest = false
                                },
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = f.strength,
                onValueChange = { v -> vm.update { it.copy(strength = v) } },
                label = { Text(stringResource(R.string.editor_strength)) },
                placeholder = { Text(stringResource(R.string.editor_strength_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val known = remember(f.name) { CommonMeds.find(f.name) }
            if (known != null && known.strengths.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    known.strengthLabels().forEach { s ->
                        FilterChip(selected = f.strength.equals(s, ignoreCase = true), onClick = { vm.update { it.copy(strength = s) } }, label = { Text(s, maxLines = 1) })
                    }
                }
            }

            FormSection(stringResource(R.string.editor_form)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MedForm.entries.forEach { option ->
                        FilterChip(
                            selected = f.form == option,
                            onClick = { vm.update { it.copy(form = option) } },
                            label = { Text(option.label(), maxLines = 1) },
                            leadingIcon = { PillBadge(colorIndex = f.colorIndex, form = option, size = 22.dp) },
                        )
                    }
                }
            }

            val linkedPlan = vm.plan
            if (linkedPlan != null) {
                PlanLinkedCard(linkedPlan.name, onOpen = { onOpenPlan(linkedPlan.id, medicationId) })
            } else {
                FormSection(stringResource(R.string.editor_dose)) {
                    Stepper(
                        text = Quantities.withUnit(f.dose, f.form),
                        onMinus = { vm.update { it.copy(dose = (it.dose - it.doseStep).coerceAtLeast(0.25)) } },
                        onPlus = { vm.update { it.copy(dose = it.dose + it.doseStep) } },
                    )
                    if (f.form == MedForm.TABLET) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.25, 0.5, 1.0, 2.0).forEach { value ->
                                FilterChip(selected = f.dose == value, onClick = { vm.update { it.copy(dose = value) } }, label = { Text(Quantities.format(value)) })
                            }
                        }
                    }
                }

                ScheduleSection(vm, errors, onEditTime = { timeDialog = it })
            }


            val presets = stringArrayResource(R.array.instruction_presets)
            FormSection(stringResource(R.string.editor_instructions)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = f.instructions.contains(preset, ignoreCase = true),
                            onClick = { vm.update { it.copy(instructions = toggleInstruction(it.instructions, preset)) } },
                            label = { Text(preset) },
                        )
                    }
                }
                OutlinedTextField(
                    value = f.instructions,
                    onValueChange = { v -> vm.update { it.copy(instructions = v) } },
                    label = { Text(stringResource(R.string.editor_other_instructions)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            FormSection(stringResource(R.string.editor_inventory)) {
                OutlinedTextField(
                    value = f.stock,
                    onValueChange = { v -> vm.update { it.copy(stock = v) } },
                    label = { Text(stringResource(R.string.editor_stock, f.form.unitPlural())) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                AdaptivePair(
                    first = { mod ->
                        OutlinedTextField(
                            value = f.unitsPerBox,
                            onValueChange = { v -> vm.update { it.copy(unitsPerBox = v.filter(Char::isDigit)) } },
                            label = { Text(stringResource(R.string.editor_units_box)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = mod,
                        )
                    },
                    second = { mod ->
                        OutlinedTextField(
                            value = f.boxPrice,
                            onValueChange = { v -> vm.update { it.copy(boxPrice = v) } },
                            label = { Text(stringResource(R.string.editor_price_box)) },
                            prefix = { Text(money.symbol + " ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = if (money.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal),
                            modifier = mod,
                        )
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.editor_low_stock), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.editor_low_stock_value, Dates.dayCount(f.lowStockDays)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconButton(onClick = { vm.update { it.copy(lowStockDays = (it.lowStockDays - 1).coerceAtLeast(1)) } }) {
                        Icon(Icons.Rounded.Remove, stringResource(R.string.editor_fewer_days))
                    }
                    Text("${f.lowStockDays}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp))
                    FilledTonalIconButton(onClick = { vm.update { it.copy(lowStockDays = (it.lowStockDays + 1).coerceAtMost(60)) } }) {
                        Icon(Icons.Rounded.Add, stringResource(R.string.editor_more_days))
                    }
                }
            }

            AdvancedToggle(expanded = advanced || f.dateError, onToggle = { advanced = !advanced })
            AnimatedVisibility(visible = advanced || f.dateError) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (vm.plan == null) FormSection(stringResource(R.string.editor_duration), hint = if (f.dateError) stringResource(R.string.editor_date_error) else null) {
                OutlinedButton(onClick = { dateDialog = "start" }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.editor_start, Dates.full(f.startDate)))
                }
                SwitchRow(stringResource(R.string.editor_has_end), checked = f.endDate != null) { on ->
                    vm.update { it.copy(endDate = if (on) it.startDate.plusDays(13) else null) }
                }
                f.endDate?.let { end ->
                    OutlinedButton(onClick = { dateDialog = "end" }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.editor_end, Dates.full(end)))
                    }
                }
            }

            AnimatedVisibility(visible = !f.isAsNeeded && vm.plan == null) {
                TaperSection(vm, onAdd = { dateDialog = "taper" })
            }

            val iconName =
                if (f.icon == PillIcon.AUTO) stringResource(R.string.editor_icon_auto, f.icon.resolve(f.form).label().lowercase()) else f.icon.label().lowercase()
            FormSection(stringResource(R.string.editor_icon_color), hint = stringResource(R.string.editor_icon_current, iconName)) {
                val color = pillColor(AppTheme.status.pillColors, f.colorIndex)
                // Cuadrícula que llena cada fila: tantas columnas como quepan con casillas de 52 a 64 dp.
                BoxWithConstraints {
                    val gap = 8.dp
                    val columns = ((maxWidth + gap) / (52.dp + gap)).toInt().coerceAtLeast(4)
                    val tile = ((maxWidth - gap * (columns - 1)) / columns).coerceAtMost(64.dp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap), maxItemsInEachRow = columns) {
                        IconOption(tile, selected = f.icon == PillIcon.AUTO, label = PillIcon.AUTO.label(), onClick = { vm.update { it.copy(icon = PillIcon.AUTO) } }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                        }
                        selectablePillIcons.forEach { option ->
                            IconOption(tile, selected = f.icon == option, label = option.label(), onClick = { vm.update { it.copy(icon = option) } }) {
                                PillGlyph(option, color, Modifier.size(if (option.isDrawnShape()) 30.dp else 24.dp))
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTheme.status.pillColors.indices.forEach { index ->
                        ColorDot(pillColor(AppTheme.status.pillColors, index), selected = f.colorIndex == index) { vm.update { it.copy(colorIndex = index) } }
                    }
                }
            }

            OutlinedTextField(
                value = f.notes,
                onValueChange = { v -> vm.update { it.copy(notes = v) } },
                label = { Text(stringResource(R.string.editor_notes)) },
                placeholder = { Text(stringResource(R.string.editor_notes_hint)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            }
            }

            if (medicationId != 0L) {
                SwitchRow(stringResource(R.string.editor_active), stringResource(R.string.editor_active_hint), checked = f.active) { on -> vm.update { it.copy(active = on) } }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    timeDialog?.let { index ->
        val existing = if (index >= 0) f.times.getOrNull(index) else null
        val initial = existing ?: (f.times.maxOrNull()?.plusHours(4) ?: LocalTime.of(8, 0))
        TimeDialog(
            initial = initial,
            initialAmount = existing?.let { f.timeDoses[it] } ?: f.dose,
            step = f.doseStep,
            form = f.form,
            onDismiss = { timeDialog = null },
            onConfirm = { time, amount ->
                vm.setTime(index, time, amount)
                timeDialog = null
            },
        )
    }

    dateDialog?.let { which ->
        val initial =
            when (which) {
                "end" -> f.endDate ?: f.startDate
                "taper" -> (f.taperSteps.lastOrNull()?.from ?: LocalDate.now()).plusDays(7)
                else -> f.startDate
            }
        DateDialog(
            initial = initial,
            onDismiss = { dateDialog = null },
            onConfirm = { date ->
                when (which) {
                    "end" -> vm.update { it.copy(endDate = date) }
                    "taper" -> vm.addTaperStep(date)
                    else -> vm.update { it.copy(startDate = date) }
                }
                dateDialog = null
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.editor_delete_title, f.name)) },
            text = { Text(stringResource(R.string.editor_delete_body)) },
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

@Composable
private fun ScheduleSection(vm: MedicationEditorViewModel, errors: Boolean, onEditTime: (Int) -> Unit) {
    val f = vm.form
    val hint =
        when {
            errors && f.timesError -> stringResource(R.string.editor_times_error)
            errors && f.daysError -> stringResource(R.string.editor_days_error)
            else -> null
        }
    FormSection(stringResource(R.string.editor_schedule_type), hint = hint) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ScheduleType.entries.forEach { type ->
                FilterChip(selected = f.scheduleType == type, onClick = { vm.update { it.copy(scheduleType = type) } }, label = { Text(type.label()) })
            }
        }
        Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (f.scheduleType) {
                ScheduleType.AS_NEEDED -> {
                    Text(stringResource(R.string.editor_prn_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.editor_prn_max), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                f.maxDailyDoses?.let { stringResource(R.string.editor_prn_max_value, it) } ?: stringResource(R.string.editor_prn_max_none),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalIconButton(onClick = { vm.update { it.copy(maxDailyDoses = (it.maxDailyDoses ?: 1).minus(1).takeIf { n -> n > 0 }) } }) {
                            Icon(Icons.Rounded.Remove, stringResource(R.string.editor_less))
                        }
                        Text("${f.maxDailyDoses ?: "—"}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp))
                        FilledTonalIconButton(onClick = { vm.update { it.copy(maxDailyDoses = ((it.maxDailyDoses ?: 0) + 1).coerceAtMost(24)) } }) {
                            Icon(Icons.Rounded.Add, stringResource(R.string.editor_more))
                        }
                    }
                }
                else -> {
                    Text(stringResource(R.string.editor_quick_frequency), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1 to R.string.wiz_times_1, 2 to R.string.wiz_times_2, 3 to R.string.wiz_times_3, 4 to R.string.wiz_times_4).forEach { (n, label) ->
                            FilterChip(selected = f.times.size == n, onClick = { vm.applyFrequency(n) }, label = { Text(stringResource(label), maxLines = 1) })
                        }
                    }
                    Text(stringResource(R.string.editor_times), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        f.times.forEachIndexed { index, time ->
                            val amount = f.timeDoses[time]
                            InputChip(
                                selected = true,
                                onClick = { onEditTime(index) },
                                label = {
                                    Text(
                                        Dates.time(time) + (amount?.let { " · ${Quantities.format(it)}" } ?: ""),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.editor_remove),
                                        modifier = Modifier.size(18.dp).clickable { vm.removeTime(index) },
                                    )
                                },
                            )
                        }
                        AssistChip(
                            onClick = { onEditTime(-1) },
                            label = { Text(stringResource(R.string.editor_add_time)) },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    when (f.scheduleType) {
                        ScheduleType.DAILY -> {
                            SwitchRow(stringResource(R.string.editor_some_days), checked = f.daysMask != Days.ALL) { some ->
                                vm.update {
                                    it.copy(daysMask = if (!some) Days.ALL else Days.bit(DayOfWeek.MONDAY) or Days.bit(DayOfWeek.WEDNESDAY) or Days.bit(DayOfWeek.FRIDAY))
                                }
                            }
                            AnimatedVisibility(visible = f.daysMask != Days.ALL) {
                                // Los círculos se reparten el ancho disponible: caben en pantallas de 320 dp.
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth()) {
                                    DayOfWeek.entries.forEach { day ->
                                        DayToggle(Dates.weekdayInitial(day), Days.contains(f.daysMask, day), Modifier.weight(1f)) {
                                            vm.update { it.copy(daysMask = it.daysMask xor Days.bit(day)) }
                                        }
                                    }
                                }
                            }
                        }
                        ScheduleType.EVERY_N_DAYS -> {
                            Stepper(
                                text = stringResource(R.string.editor_every_n, f.intervalDays),
                                onMinus = { vm.update { it.copy(intervalDays = (it.intervalDays - 1).coerceAtLeast(2)) } },
                                onPlus = { vm.update { it.copy(intervalDays = (it.intervalDays + 1).coerceAtMost(365)) } },
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 7, 14, 28).forEach { n ->
                                    FilterChip(
                                        selected = f.intervalDays == n,
                                        onClick = { vm.update { it.copy(intervalDays = n) } },
                                        label = { Text(if (n == 7) stringResource(R.string.editor_weekly) else stringResource(R.string.editor_every_n, n)) },
                                    )
                                }
                            }
                            Text(
                                stringResource(R.string.editor_every_n_hint, Dates.full(f.startDate)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ScheduleType.CYCLE -> {
                            LabeledStepper(stringResource(R.string.editor_cycle_on), f.cycleOnDays, onChange = { n -> vm.update { it.copy(cycleOnDays = n.coerceIn(1, 365)) } })
                            LabeledStepper(stringResource(R.string.editor_cycle_off), f.cycleOffDays, onChange = { n -> vm.update { it.copy(cycleOffDays = n.coerceIn(0, 365)) } })
                            Text(
                                stringResource(R.string.editor_cycle_hint, Dates.full(f.startDate)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ScheduleType.AS_NEEDED -> Unit
                    }
                }
            }
        }
    }
}

/** Fila que despliega o pliega las opciones menos usadas. */
@Composable
private fun AdvancedToggle(expanded: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "advancedChevron")
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onToggle),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (expanded) R.string.editor_fewer_options else R.string.editor_more_options), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.editor_more_options_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.rotate(rotation))
        }
    }
}

@Composable
private fun TaperSection(vm: MedicationEditorViewModel, onAdd: () -> Unit) {
    val f = vm.form
    FormSection(stringResource(R.string.editor_taper), hint = stringResource(R.string.editor_taper_hint)) {
        f.taperSteps.forEachIndexed { index, step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.editor_taper_step, Dates.short(step.from)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = { vm.changeTaperStep(index, step.amount - f.doseStep) }) { Icon(Icons.Rounded.Remove, stringResource(R.string.editor_less)) }
                FitText(
                    Quantities.withUnit(step.amount, f.form),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(96.dp),
                )
                FilledTonalIconButton(onClick = { vm.changeTaperStep(index, step.amount + f.doseStep) }) { Icon(Icons.Rounded.Add, stringResource(R.string.editor_more)) }
                IconButton(onClick = { vm.removeTaperStep(index) }) { Icon(Icons.Rounded.Close, stringResource(R.string.editor_remove)) }
            }
        }
        AssistChip(
            onClick = onAdd,
            label = { Text(stringResource(R.string.editor_taper_add)) },
            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
        )
    }
}

private fun toggleInstruction(current: String, preset: String): String {
    val parts = current.split(',', '·').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
    val existing = parts.indexOfFirst { it.equals(preset, ignoreCase = true) }
    if (existing >= 0) parts.removeAt(existing) else parts += preset
    return parts.joinToString(", ")
}

@Composable
private fun FormSection(
    title: String,
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            content()
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Stepper(text: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = onMinus) { Icon(Icons.Rounded.Remove, stringResource(R.string.editor_less)) }
        FitText(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        FilledTonalIconButton(onClick = onPlus) { Icon(Icons.Rounded.Add, stringResource(R.string.editor_more)) }
    }
}

@Composable
private fun LabeledStepper(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { onChange(value - 1) }) { Icon(Icons.Rounded.Remove, stringResource(R.string.editor_less)) }
        Text("$value", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp))
        FilledTonalIconButton(onClick = { onChange(value + 1) }) { Icon(Icons.Rounded.Add, stringResource(R.string.editor_more)) }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun DayToggle(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(if (selected) scheme.primary else scheme.surfaceContainerHighest, label = "day")
    val content by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "dayText")
    Box(
        modifier = modifier.aspectRatio(1f).clip(CircleShape).background(background).selectable(selected = selected, role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { FitText(label, color = content, fontWeight = FontWeight.SemiBold) }
}

/** Casilla del selector de íconos. */
@Composable
private fun IconOption(
    size: Dp,
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh, label = "iconBg")
    val border by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "iconBorder")
    val scale by animateFloatAsState(if (selected) 1.06f else 1f, spring(dampingRatio = 0.5f), label = "iconScale")
    Box(
        modifier =
            Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(16.dp))
                .background(background)
                .border(2.dp, border, RoundedCornerShape(16.dp))
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Dos campos lado a lado o, si no hay ancho suficiente, uno bajo el otro. */
@Composable
private fun AdaptivePair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints {
        if (maxWidth / LocalDensity.current.fontScale >= 300.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ColorDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(color)
                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    initial: LocalTime,
    initialAmount: Double,
    step: Double,
    form: MedForm,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime, Double) -> Unit,
) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    var amount by remember { mutableDoubleStateOf(initialAmount) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.editor_time_dialog)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state = state)
                Text(stringResource(R.string.editor_time_dose_label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.fillMaxWidth())
                Stepper(Quantities.withUnit(amount, form), onMinus = { amount = (amount - step).coerceAtLeast(0.25) }, onPlus = { amount += step })
                Text(stringResource(R.string.editor_time_dose_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute), amount) }) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                if (millis != null) onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()) else onDismiss()
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) { DatePicker(state = state) }
}

/** Remedio de un tratamiento: cantidad, horarios y término se cambian solo en el tratamiento. */
@Composable
private fun PlanLinkedCard(planName: String, onOpen: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.editor_plan_title, planName), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.editor_plan_body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { FitText(stringResource(R.string.editor_plan_open)) }
        }
    }
}
