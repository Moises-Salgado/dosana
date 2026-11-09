package com.farmatrack.app.ui.effects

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.data.db.Severity
import com.farmatrack.app.data.db.SideEffect
import com.farmatrack.app.domain.Dates
import com.farmatrack.app.domain.displayName
import com.farmatrack.app.ui.appContainer
import com.farmatrack.app.ui.components.EmptyState
import com.farmatrack.app.ui.components.NoticeCard
import com.farmatrack.app.ui.components.ScreenHeader
import com.farmatrack.app.ui.components.SectionTitle
import com.farmatrack.app.ui.components.StatusPill
import com.farmatrack.app.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val commonSymptoms =
    listOf(
        "Dolor de cabeza", "Náuseas", "Mareos", "Somnolencia", "Insomnio", "Dolor de estómago",
        "Diarrea", "Estreñimiento", "Cansancio", "Sequedad de boca", "Picazón o sarpullido", "Tos seca",
        "Palpitaciones", "Hinchazón",
    )

data class SeverityColors(val container: Color, val content: Color, val accent: Color)

@Composable
fun severityColors(severity: Severity): SeverityColors {
    val status = AppTheme.status
    val scheme = MaterialTheme.colorScheme
    return when (severity) {
        Severity.MILD -> SeverityColors(status.successContainer, status.onSuccessContainer, status.success)
        Severity.MODERATE -> SeverityColors(status.warningContainer, status.onWarningContainer, status.warning)
        Severity.SEVERE -> SeverityColors(scheme.errorContainer, scheme.onErrorContainer, scheme.error)
    }
}

@Composable
fun EffectsScreen() {
    val container = appContainer()
    val vm: EffectsViewModel = viewModel { EffectsViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<SideEffect?>(null) }
    val zone = vm.zone()
    val today = LocalDate.now(zone)

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Registrar síntoma") },
            )
        },
    ) { inner ->
        LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(bottom = 96.dp)) {
            item { ScreenHeader(title = "Efectos secundarios", subtitle = "Bitácora de síntomas para tu médico") }
            item { SeveritySummary(state.last30, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            if (!state.loading && state.groups.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Healing,
                        title = "Sin síntomas registrados",
                        message =
                            "Si sientes alguna molestia después de tomar un medicamento (dolor de cabeza, náuseas, mareos…), " +
                                "anótala aquí con su severidad. Aparecerá en el reporte para tu médico.",
                    )
                }
            }
            state.groups.forEach { (date, effects) ->
                item(key = "d$date") { SectionTitle(Dates.relativeDay(date, today), modifier = Modifier.padding(top = 8.dp)) }
                items(effects, key = { it.id }) { effect ->
                    EffectCard(
                        effect = effect,
                        zone = zone,
                        onDelete = { toDelete = effect },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem(),
                    )
                }
            }
        }
    }

    if (adding) {
        AddEffectSheet(
            medications = state.medications,
            onDismiss = { adding = false },
            onSave = { med, symptom, severity, notes, at ->
                vm.add(med, symptom, severity, notes, at)
                adding = false
            },
        )
    }

    toDelete?.let { effect ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Borrar este registro?") },
            text = { Text("${effect.symptom} (${effect.severity.label.lowercase()}) dejará de aparecer en el reporte.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(effect.id)
                    toDelete = null
                }) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SeveritySummary(counts: Map<Severity, Int>, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Últimos 30 días", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Severity.entries.forEach { severity ->
                    val colors = severityColors(severity)
                    Surface(color = colors.container, contentColor = colors.content, shape = MaterialTheme.shapes.medium, modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${counts[severity] ?: 0}", style = MaterialTheme.typography.headlineSmall)
                            Text(severity.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectCard(
    effect: SideEffect,
    zone: ZoneId,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = severityColors(effect.severity)
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Surface(color = colors.accent, shape = MaterialTheme.shapes.small, modifier = Modifier.size(width = 6.dp, height = 44.dp)) {}
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(effect.symptom, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(8.dp))
                    StatusPill(effect.severity.label, colors.container, colors.content)
                }
                val time = Dates.time(effect.occurredAt.atZone(zone).toLocalTime())
                Text(
                    listOfNotNull(time, effect.medicationName?.let { "tras $it" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (effect.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(effect.notes, style = MaterialTheme.typography.bodyMedium)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Borrar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEffectSheet(
    medications: List<Medication>,
    onDismiss: () -> Unit,
    onSave: (Medication?, String, Severity, String, Instant) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var medId by rememberSaveable { mutableLongStateOf(-1L) }
    var symptom by rememberSaveable { mutableStateOf("") }
    var severity by rememberSaveable { mutableStateOf(Severity.MILD) }
    var notes by rememberSaveable { mutableStateOf("") }
    var hoursAgo by rememberSaveable { mutableStateOf(0) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Registrar síntoma", style = MaterialTheme.typography.titleLarge)

            Text("¿Qué sentiste?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                commonSymptoms.forEach { option ->
                    FilterChip(selected = symptom == option, onClick = { symptom = option }, label = { Text(option) })
                }
            }
            OutlinedTextField(
                value = symptom,
                onValueChange = { symptom = it },
                label = { Text("Síntoma") },
                placeholder = { Text("Escríbelo si no está en la lista") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Severidad", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Severity.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = severity == option,
                        onClick = { severity = option },
                        shape = SegmentedButtonDefaults.itemShape(index, Severity.entries.size),
                    ) { Text(option.label) }
                }
            }
            Text(severity.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (severity == Severity.SEVERE) {
                NoticeCard(
                    icon = Icons.Rounded.LocalHospital,
                    title = "Si es intenso o empeora, busca atención",
                    message = "Ante dificultad para respirar, hinchazón de cara o labios, dolor de pecho o desmayo, llama a emergencias.",
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                )
            }

            Text("¿Después de qué medicamento?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FilterChip(selected = medId == -1L, onClick = { medId = -1L }, label = { Text("No estoy seguro") })
                medications.forEach { med ->
                    FilterChip(
                        selected = medId == med.id,
                        onClick = { medId = med.id },
                        label = { Text(med.displayName()) },
                        leadingIcon = if (medId == med.id) ({ Icon(Icons.Rounded.Medication, null, Modifier.size(18.dp)) }) else null,
                    )
                }
            }

            Text("¿Cuándo?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Ahora", 1 to "Hace 1 h", 3 to "Hace 3 h", 6 to "Hace 6 h", 12 to "Hace 12 h").forEach { (h, label) ->
                    FilterChip(selected = hoursAgo == h, onClick = { hoursAgo = h }, label = { Text(label) })
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notas (opcional)") },
                placeholder = { Text("Ej.: empezó 30 min después del desayuno") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    val med = medications.firstOrNull { it.id == medId }
                    onSave(med, symptom, severity, notes, Instant.now().minusSeconds(hoursAgo * 3600L))
                },
                enabled = symptom.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Guardar en la bitácora", fontWeight = FontWeight.SemiBold) }
        }
    }
}
