package com.dosana.app.ui.pills

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.domain.Dates
import com.dosana.app.domain.MoneyFormat
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.Schedule
import com.dosana.app.domain.StockLevel
import com.dosana.app.domain.displayName
import com.dosana.app.domain.frequencyText
import com.dosana.app.domain.unitPlural
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.EmptyState
import com.dosana.app.ui.components.PillBadge
import com.dosana.app.ui.components.ProgressBar
import com.dosana.app.ui.components.ScreenHeader
import com.dosana.app.ui.components.StatusPill
import com.dosana.app.ui.profiles.ProfileSwitcherButton
import com.dosana.app.ui.theme.AppTheme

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
                text = { Text(stringResource(R.string.pills_add)) },
            )
        },
    ) { inner ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                ScreenHeader(title = stringResource(R.string.pills_title), subtitle = stringResource(R.string.pills_subtitle)) { ProfileSwitcherButton() }
            }
            if (!state.loading && state.items.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Inventory2,
                        title = stringResource(R.string.pills_empty_title),
                        message = stringResource(R.string.pills_empty_body),
                        action = { Button(onClick = onAddMedication) { Text(stringResource(R.string.action_add_medication)) } },
                    )
                }
                return@LazyColumn
            }
            if (state.items.isNotEmpty()) item { SummaryCard(state, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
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
                Text(stringResource(R.string.pills_monthly_title), style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(6.dp))
            Text(if (state.pricedCount == 0) "—" else state.money.format(state.monthlyTotal), style = MaterialTheme.typography.headlineLarge)
            val activeCount = state.items.count { it.medication.active }
            val detail =
                buildString {
                    append(pluralStringResource(R.plurals.pills_active_count, activeCount, activeCount))
                    if (state.pricedCount < activeCount) append(" · ").append(stringResource(R.string.pills_unpriced, activeCount - state.pricedCount))
                }
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            if (state.lowCount > 0) {
                Spacer(Modifier.height(10.dp))
                StatusPill(
                    text = stringResource(R.string.pills_low_count, state.lowCount),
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
                PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(med.displayName(), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.pills_at_home, Quantities.withUnit(med.stock, med.form)) + " · " + med.frequencyText(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!med.active) {
                    StatusPill(stringResource(R.string.pills_suspended), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(14.dp))
            val headline =
                when {
                    !med.active -> stringResource(R.string.pills_paused_line)
                    status.level == StockLevel.OUT -> stringResource(R.string.pills_out)
                    status.level == StockLevel.NO_SCHEDULE && Schedule.isAsNeeded(med) -> stringResource(R.string.pills_as_needed_no_use)
                    status.level == StockLevel.NO_SCHEDULE -> stringResource(R.string.pills_no_schedule)
                    status.estimatedFromHistory -> stringResource(R.string.pills_lasts_estimated, Dates.dayCount(status.daysLeft ?: 0))
                    else -> stringResource(R.string.pills_lasts, Dates.dayCount(status.daysLeft ?: 0), status.runOutDate?.let(Dates::short).orEmpty())
                }
            Text(headline, style = MaterialTheme.typography.labelLarge, color = levelColor)
            Spacer(Modifier.height(6.dp))
            val fraction = if (status.level == StockLevel.NO_SCHEDULE) 0f else ((status.daysLeft ?: 0) / 30f).coerceIn(0.02f, 1f)
            ProgressBar(fraction = fraction, color = levelColor)
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints {
                // Con poco ancho (o letra grande) el botón baja a su propia fila.
                val stacked = maxWidth / LocalDensity.current.fontScale < 250.dp
                val costInfo: @Composable (Modifier) -> Unit = { mod ->
                    Column(mod) {
                        val cost = status.monthlyCost
                        Text(
                            if (cost != null) stringResource(R.string.pills_per_month, money.format(cost)) else stringResource(R.string.pills_add_price),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (cost != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        status.boxesPerMonth?.takeIf { it > 0 }?.let { boxes ->
                            val rounded = Math.round(boxes * 10) / 10.0
                            Text(
                                pluralStringResource(
                                    R.plurals.pills_boxes_month,
                                    if (rounded == 1.0) 1 else 2,
                                    Quantities.format(rounded),
                                    "${Quantities.format(Math.round(status.monthlyUnits * 10) / 10.0)} ${med.form.unitPlural()}",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val refill: @Composable (Modifier) -> Unit = { mod ->
                    FilledTonalButton(onClick = onRefill, modifier = mod) {
                        Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.pills_restock), maxLines = 1)
                    }
                }
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        costInfo(Modifier.fillMaxWidth())
                        refill(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        costInfo(Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        refill(Modifier)
                    }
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
    var custom by rememberSaveable { mutableStateOf("") }
    var exact by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.refill_title, med.displayName()), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.refill_now, Quantities.withUnit(med.stock, med.form)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            val perBox = med.unitsPerBox?.takeIf { it > 0 }
            if (perBox != null) {
                Text(stringResource(R.string.refill_bought), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { boxes ->
                        Button(onClick = { onAdd(boxes * perBox.toDouble()) }) { Text(pluralStringResource(R.plurals.refill_boxes, boxes, boxes, boxes * perBox)) }
                    }
                }
                Spacer(Modifier.height(20.dp))
            } else {
                Text(stringResource(R.string.refill_tip), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
            }
            Text(stringResource(R.string.refill_custom), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it },
                    label = { Text(stringResource(R.string.refill_add_units, med.form.unitPlural())) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                val value = Quantities.parse(custom)
                Button(onClick = { value?.let(onAdd) }, enabled = value != null && value > 0) { Text(stringResource(R.string.refill_add_action)) }
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.refill_exact), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = exact,
                    onValueChange = { exact = it },
                    label = { Text(stringResource(R.string.refill_exact_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                val value = Quantities.parse(exact)
                OutlinedButton(onClick = { value?.let(onSet) }, enabled = value != null && value >= 0) { Text(stringResource(R.string.action_save)) }
            }
        }
    }
}
