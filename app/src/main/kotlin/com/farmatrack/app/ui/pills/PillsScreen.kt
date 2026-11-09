package com.farmatrack.app.ui.pills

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farmatrack.app.domain.Dates
import com.farmatrack.app.domain.MoneyFormat
import com.farmatrack.app.domain.Quantities
import com.farmatrack.app.domain.StockLevel
import com.farmatrack.app.domain.displayName
import com.farmatrack.app.ui.appContainer
import com.farmatrack.app.ui.components.EmptyState
import com.farmatrack.app.ui.components.PillBadge
import com.farmatrack.app.ui.components.ProgressBar
import com.farmatrack.app.ui.components.ScreenHeader
import com.farmatrack.app.ui.components.StatusPill
import com.farmatrack.app.ui.theme.AppTheme
import java.util.Locale

@Composable
fun PillsScreen(
    onAddMedication: () -> Unit,
    onEditMedication: (Long) -> Unit,
) {
    val container = appContainer()
    val vm: PillsViewModel = viewModel { PillsViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    var refillTarget by remember { mutableStateOf<PillItem?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddMedication,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Agregar") },
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item { ScreenHeader(title = "Pastillas", subtitle = "Inventario en casa y gasto mensual") }
            if (!state.loading && state.items.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Inventory2,
                        title = "Sin medicamentos aún",
                        message =
                            "Registra cuántas pastillas tienes en casa y el precio por caja: calcularemos para cuántos " +
                                "días te alcanzan y cuánto gastas al mes.",
                        action = { Button(onClick = onAddMedication) { Text("Agregar medicamento") } },
                    )
                }
                return@LazyColumn
            }
            if (state.items.isNotEmpty()) {
                item { SummaryCard(state, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            }
            items(state.items, key = { it.medication.id }) { item ->
                PillCard(
                    item = item,
                    money = state.money,
                    onClick = { onEditMedication(item.medication.id) },
                    onRefill = { refillTarget = item },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).animateItem(),
                )
            }
        }
    }

    refillTarget?.let { target ->
        // Busca la versión más reciente por si el stock cambió con la hoja abierta.
        val current = state.items.firstOrNull { it.medication.id == target.medication.id } ?: target
        RefillSheet(
            item = current,
            onDismiss = { refillTarget = null },
            onAdd = { units ->
                vm.refill(current.medication.id, units)
                refillTarget = null
            },
            onSet = { units ->
                vm.setStock(current.medication.id, units)
                refillTarget = null
            },
        )
    }
}

@Composable
private fun SummaryCard(state: PillsUiState, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Gasto mensual estimado", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (state.pricedCount == 0) "—" else state.money.format(state.monthlyTotal),
                style = MaterialTheme.typography.headlineLarge,
            )
            val activeCount = state.items.count { it.medication.active }
            val detail =
                buildString {
                    append("$activeCount medicamento${if (activeCount == 1) "" else "s"} activo${if (activeCount == 1) "" else "s"}")
                    if (state.pricedCount < activeCount) append(" · ${activeCount - state.pricedCount} sin precio registrado")
                }
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            if (state.lowCount > 0) {
                Spacer(Modifier.height(10.dp))
                StatusPill(
                    text = "${state.lowCount} por agotarse",
                    container = AppTheme.status.warningContainer,
                    content = AppTheme.status.onWarningContainer,
                    icon = Icons.Rounded.WarningAmber,
                )
            }
        }
    }
}

@Composable
private fun PillCard(
    item: PillItem,
    money: MoneyFormat,
    onClick: () -> Unit,
    onRefill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val med = item.medication
    val status = item.status
    val colors = AppTheme.status
    val levelColor: Color =
        when (status.level) {
            StockLevel.OUT -> MaterialTheme.colorScheme.error
            StockLevel.LOW -> colors.warning
            StockLevel.OK -> colors.success
            StockLevel.NO_SCHEDULE -> MaterialTheme.colorScheme.outline
        }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillBadge(colorIndex = med.colorIndex, form = med.form)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(med.displayName(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${Quantities.withUnit(med.stock, med.form)} en casa",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!med.active) {
                    StatusPill(
                        "Suspendido",
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            val headline =
                when (status.level) {
                    StockLevel.OUT -> "Sin stock para la próxima toma"
                    StockLevel.NO_SCHEDULE -> if (med.active) "Sin horario: no se calcula duración" else "Tratamiento suspendido"
                    else -> {
                        val days = status.daysLeft ?: 0
                        val until = status.runOutDate?.let { " · hasta el ${Dates.short(it)}" }.orEmpty()
                        "Alcanza para $days día${if (days == 1) "" else "s"}$until"
                    }
                }
            Text(headline, style = MaterialTheme.typography.labelLarge, color = levelColor)
            Spacer(Modifier.height(6.dp))
            val fraction =
                when (status.level) {
                    StockLevel.NO_SCHEDULE -> 0f
                    else -> ((status.daysLeft ?: 0) / 30f).coerceIn(0.02f, 1f)
                }
            ProgressBar(fraction = fraction, color = levelColor)
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val cost = status.monthlyCost
                    Text(
                        if (cost != null) "${money.format(cost)} al mes" else "Agrega precio y unidades por caja",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (cost != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    status.boxesPerMonth?.takeIf { it > 0 }?.let { boxes ->
                        Text(
                            "${String.format(Locale.forLanguageTag("es-CL"), "%.1f", boxes)} cajas/mes · ${Quantities.format(status.monthlyUnits)} ${med.form.unitPlural}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FilledTonalButton(onClick = onRefill) {
                    Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reponer")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefillSheet(
    item: PillItem,
    onDismiss: () -> Unit,
    onAdd: (Double) -> Unit,
    onSet: (Double) -> Unit,
) {
    val med = item.medication
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var custom by rememberSaveable { mutableStateOf("") }
    var exact by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text("Reponer ${med.displayName()}", style = MaterialTheme.typography.titleLarge)
            Text(
                "Ahora tienes ${Quantities.withUnit(med.stock, med.form)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            val perBox = med.unitsPerBox?.takeIf { it > 0 }
            if (perBox != null) {
                Text("Compré…", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { boxes ->
                        Button(onClick = { onAdd(boxes * perBox.toDouble()) }) {
                            Text("+$boxes caja${if (boxes == 1) "" else "s"} (${boxes * perBox})")
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            } else {
                Text(
                    "Tip: registra las unidades por caja al editar el medicamento para reponer con un toque.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
            }
            Text("Cantidad personalizada", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it },
                    label = { Text("Agregar ${med.form.unitPlural}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                val value = Quantities.parse(custom)
                Button(onClick = { value?.let(onAdd) }, enabled = value != null && value > 0) { Text("Sumar") }
            }
            Spacer(Modifier.height(20.dp))
            Text("Corregir stock (conteo real)", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = exact,
                    onValueChange = { exact = it },
                    label = { Text("Tengo exactamente") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                val value = Quantities.parse(exact)
                OutlinedButton(onClick = { value?.let(onSet) }, enabled = value != null && value >= 0) { Text("Guardar") }
            }
        }
    }
}
