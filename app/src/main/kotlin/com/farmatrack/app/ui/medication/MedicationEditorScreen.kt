package com.farmatrack.app.ui.medication

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farmatrack.app.data.db.Days
import com.farmatrack.app.data.db.MedForm
import com.farmatrack.app.domain.Dates
import com.farmatrack.app.domain.Quantities
import com.farmatrack.app.ui.appContainer
import com.farmatrack.app.ui.components.PillBadge
import com.farmatrack.app.ui.components.pillColor
import com.farmatrack.app.ui.theme.AppTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

private val instructionPresets = listOf("Con comida", "En ayunas", "Antes de dormir", "Con abundante agua", "No masticar")
private val dayLetters =
    listOf(
        DayOfWeek.MONDAY to "L",
        DayOfWeek.TUESDAY to "M",
        DayOfWeek.WEDNESDAY to "X",
        DayOfWeek.THURSDAY to "J",
        DayOfWeek.FRIDAY to "V",
        DayOfWeek.SATURDAY to "S",
        DayOfWeek.SUNDAY to "D",
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationEditorScreen(
    medicationId: Long,
    onClose: () -> Unit,
) {
    val container = appContainer()
    val vm: MedicationEditorViewModel =
        viewModel(key = "editor_$medicationId") { MedicationEditorViewModel(container, medicationId) }
    val f = vm.form
    val money by vm.money.collectAsStateWithLifecycle()
    val errors = vm.showErrors
    var timeDialog by remember { mutableStateOf<Int?>(null) } // índice a editar; -1 = nuevo
    var dateDialog by remember { mutableStateOf<String?>(null) } // "start" | "end"
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(if (medicationId == 0L) "Nuevo medicamento" else "Editar medicamento") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver") }
                },
                actions = {
                    if (medicationId != 0L) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar")
                        }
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
                    Text(if (medicationId == 0L) "Guardar medicamento" else "Guardar cambios")
                }
            }
        },
    ) { inner ->
        if (!vm.loaded) return@Scaffold
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillBadge(colorIndex = f.colorIndex, form = f.form, size = 56.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = f.name,
                        onValueChange = { v -> vm.update { it.copy(name = v) } },
                        label = { Text("Nombre del medicamento *") },
                        placeholder = { Text("Ej.: Metformina") },
                        singleLine = true,
                        isError = errors && f.nameError,
                        supportingText = if (errors && f.nameError) ({ Text("Escribe el nombre") }) else null,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            OutlinedTextField(
                value = f.strength,
                onValueChange = { v -> vm.update { it.copy(strength = v) } },
                label = { Text("Concentración") },
                placeholder = { Text("Ej.: 850 mg") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            FormSection("Presentación") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MedForm.entries.forEach { option ->
                        FilterChip(
                            selected = f.form == option,
                            onClick = { vm.update { it.copy(form = option) } },
                            label = { Text(option.label) },
                        )
                    }
                }
            }

            FormSection("Dosis por toma") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = { vm.update { it.copy(dose = (it.dose - it.doseStep).coerceAtLeast(0.25)) } },
                    ) { Icon(Icons.Rounded.Remove, contentDescription = "Menos") }
                    Text(
                        Quantities.withUnit(f.dose, f.form),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalIconButton(onClick = { vm.update { it.copy(dose = it.dose + it.doseStep) } }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Más")
                    }
                }
                if (f.form == MedForm.TABLET) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.25, 0.5, 1.0, 2.0).forEach { value ->
                            FilterChip(
                                selected = f.dose == value,
                                onClick = { vm.update { it.copy(dose = value) } },
                                label = { Text(Quantities.format(value)) },
                            )
                        }
                    }
                }
            }

            FormSection("Horarios", hint = if (f.times.isEmpty()) "Sin horario: no aparecerá en \"Hoy\" (uso según necesidad)." else null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    f.times.forEachIndexed { index, time ->
                        InputChip(
                            selected = true,
                            onClick = { timeDialog = index },
                            label = { Text(Dates.time(time), fontWeight = FontWeight.SemiBold) },
                            trailingIcon = {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Quitar",
                                    modifier =
                                        Modifier.size(18.dp).clickable {
                                            vm.update { it.copy(times = it.times.filterIndexed { i, _ -> i != index }) }
                                        },
                                )
                            },
                        )
                    }
                    AssistChip(
                        onClick = { timeDialog = -1 },
                        label = { Text("Agregar horario") },
                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                    )
                }
                Text("Frecuencia rápida", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "1 vez al día", 2 to "Cada 12 h", 3 to "Cada 8 h", 4 to "Cada 6 h").forEach { (n, label) ->
                        FilterChip(selected = f.times.size == n, onClick = { vm.applyFrequency(n) }, label = { Text(label) })
                    }
                }
            }

            FormSection("Días", hint = if (errors && f.daysError) "Elige al menos un día." else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Todos los días", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(
                        checked = f.daysMask == Days.ALL,
                        onCheckedChange = { all ->
                            vm.update { it.copy(daysMask = if (all) Days.ALL else Days.bit(DayOfWeek.MONDAY) or Days.bit(DayOfWeek.WEDNESDAY) or Days.bit(DayOfWeek.FRIDAY)) }
                        },
                    )
                }
                if (f.daysMask != Days.ALL) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        dayLetters.forEach { (day, letter) ->
                            val on = Days.contains(f.daysMask, day)
                            DayToggle(letter, on) { vm.update { it.copy(daysMask = it.daysMask xor Days.bit(day)) } }
                        }
                    }
                }
            }

            FormSection("Indicaciones") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    instructionPresets.forEach { preset ->
                        val selected = f.instructions.contains(preset, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { vm.update { it.copy(instructions = toggleInstruction(it.instructions, preset)) } },
                            label = { Text(preset) },
                        )
                    }
                }
                OutlinedTextField(
                    value = f.instructions,
                    onValueChange = { v -> vm.update { it.copy(instructions = v) } },
                    label = { Text("Otras indicaciones") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            FormSection("Duración del tratamiento", hint = if (f.dateError) "La fecha de término es anterior al inicio." else null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { dateDialog = "start" }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Inicio: ${Dates.full(f.startDate)}")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tiene fecha de término", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(
                        checked = f.endDate != null,
                        onCheckedChange = { on -> vm.update { it.copy(endDate = if (on) it.startDate.plusDays(13) else null) } },
                    )
                }
                f.endDate?.let { end ->
                    OutlinedButton(onClick = { dateDialog = "end" }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Término: ${Dates.full(end)}")
                    }
                }
            }

            FormSection("Inventario y precio") {
                OutlinedTextField(
                    value = f.stock,
                    onValueChange = { v -> vm.update { it.copy(stock = v) } },
                    label = { Text("Stock actual en casa (${f.form.unitPlural})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = f.unitsPerBox,
                        onValueChange = { v -> vm.update { it.copy(unitsPerBox = v.filter(Char::isDigit)) } },
                        label = { Text("Unidades por caja") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = f.boxPrice,
                        onValueChange = { v -> vm.update { it.copy(boxPrice = v) } },
                        label = { Text("Precio por caja") },
                        prefix = { Text(money.currency.getSymbol(com.farmatrack.app.domain.MoneyFormat.localeFor(money.currency.currencyCode)) + " ") },
                        singleLine = true,
                        keyboardOptions =
                            KeyboardOptions(keyboardType = if (money.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Avisarme cuando alcance para", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${f.lowStockDays} día${if (f.lowStockDays == 1) "" else "s"} o menos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconButton(onClick = { vm.update { it.copy(lowStockDays = (it.lowStockDays - 1).coerceAtLeast(1)) } }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Menos días")
                    }
                    Text("${f.lowStockDays}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp))
                    FilledTonalIconButton(onClick = { vm.update { it.copy(lowStockDays = (it.lowStockDays + 1).coerceAtMost(60)) } }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Más días")
                    }
                }
            }

            FormSection("Color para identificarlo") {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    AppTheme.status.pillColors.indices.forEach { index ->
                        val color = pillColor(AppTheme.status.pillColors, index)
                        ColorDot(color, selected = f.colorIndex == index) { vm.update { it.copy(colorIndex = index) } }
                    }
                }
            }

            OutlinedTextField(
                value = f.notes,
                onValueChange = { v -> vm.update { it.copy(notes = v) } },
                label = { Text("Notas (opcional)") },
                placeholder = { Text("Ej.: recetado por la Dra. Soto para la presión") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            if (medicationId != 0L) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tratamiento activo", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Desactívalo para suspenderlo sin borrar su historial.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = f.active, onCheckedChange = { on -> vm.update { it.copy(active = on) } })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    timeDialog?.let { index ->
        val initial = if (index >= 0) f.times.getOrNull(index) else null
        TimeDialog(
            initial = initial ?: (f.times.maxOrNull()?.plusHours(4) ?: LocalTime.of(8, 0)),
            onDismiss = { timeDialog = null },
            onConfirm = { time ->
                vm.update { form ->
                    val list = form.times.toMutableList()
                    if (index >= 0 && index < list.size) list[index] = time else list += time
                    form.copy(times = list.distinct().sorted())
                }
                timeDialog = null
            },
        )
    }

    dateDialog?.let { which ->
        val initial = if (which == "end") f.endDate ?: f.startDate else f.startDate
        DateDialog(
            initial = initial,
            onDismiss = { dateDialog = null },
            onConfirm = { date ->
                vm.update { if (which == "end") it.copy(endDate = date) else it.copy(startDate = date) }
                dateDialog = null
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar ${f.name}?") },
            text = {
                Text(
                    "Se borrará su historial de tomas. Si solo quieres dejar de tomarlo, desactiva \"Tratamiento activo\" " +
                        "para conservar el historial en el reporte médico.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(onClose)
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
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
            if (hint != null) {
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DayToggle(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primary else scheme.surfaceContainerHighest)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ColorDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .then(
                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier,
                )
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Seleccionado", tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hora de la toma") },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("Aceptar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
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
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) {
        DatePicker(state = state)
    }
}
