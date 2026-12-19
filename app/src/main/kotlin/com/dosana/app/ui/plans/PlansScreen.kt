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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.domain.Dates
import com.dosana.app.domain.PlanDrafts
import com.dosana.app.domain.PlanMedProgress
import com.dosana.app.domain.PlanMedState
import com.dosana.app.domain.PlanProgress
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.displayName
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.EmptyState
import com.dosana.app.ui.components.PillBadge
import com.dosana.app.ui.components.ScreenHeader
import com.dosana.app.ui.components.StatusPill
import com.dosana.app.ui.profiles.ProfileSwitcherButton
import com.dosana.app.ui.theme.AppTheme

/** Pestaña Tratamientos: recetas que agrupan medicamentos, con lo de hoy y cuándo termina cada uno. */
@Composable
fun PlansScreen(
    onNewPlan: () -> Unit,
    onEditPlan: (planId: Long) -> Unit,
    onAddMedication: (planId: Long) -> Unit,
    onOpenMedication: (planId: Long, medicationId: Long) -> Unit,
) {
    val container = appContainer()
    val vm: PlansViewModel = viewModel { PlansViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    var showFinished by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            if (state.plans.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onNewPlan,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.plans_add), maxLines = 1) },
                )
            }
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
                        action = { Button(onClick = onNewPlan) { Text(stringResource(R.string.plans_add)) } },
                    )
                }
                return@LazyColumn
            }
            val (current, finished) = state.plans.partition { !it.finished }
            items(current, key = { it.plan.id }) { progress ->
                PlanCard(
                    progress = progress,
                    onEdit = { onEditPlan(progress.plan.id) },
                    onAddMedication = { onAddMedication(progress.plan.id) },
                    onOpenMedication = { onOpenMedication(progress.plan.id, it) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).animateItem(),
                )
            }
            if (finished.isNotEmpty()) {
                item {
                    TextButton(onClick = { showFinished = !showFinished }, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(if (showFinished) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (showFinished) stringResource(R.string.plans_hide_finished) else pluralStringResource(R.plurals.plans_show_finished, finished.size, finished.size),
                            maxLines = 1,
                        )
                    }
                }
                if (showFinished) {
                    items(finished, key = { it.plan.id }) { progress ->
                        PlanCard(
                            progress = progress,
                            onEdit = { onEditPlan(progress.plan.id) },
                            onAddMedication = { onAddMedication(progress.plan.id) },
                            onOpenMedication = { onOpenMedication(progress.plan.id, it) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).animateItem(),
                        )
                    }
                }
            }
        }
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
                    StatusPill(stringResource(R.string.plans_done), status.successContainer, status.onSuccessContainer, icon = Icons.Rounded.CheckCircle)
                }
            }
            Spacer(Modifier.height(6.dp))
            val headline =
                when {
                    progress.day == 0 -> stringResource(R.string.plans_starts_on, Dates.short(progress.meds.minOfOrNull { it.medication.startDate } ?: plan.startDate))
                    progress.finished -> stringResource(R.string.plans_finished_on, Dates.short(progress.endDate!!))
                    progress.endDate != null -> stringResource(R.string.plans_day, progress.day) + " · " + stringResource(R.string.plans_ends, Dates.short(progress.endDate))
                    progress.meds.isEmpty() -> stringResource(R.string.plans_day, progress.day)
                    else -> stringResource(R.string.plans_day, progress.day) + " · " + stringResource(R.string.plans_permanent)
                }
            Text(headline, style = MaterialTheme.typography.labelLarge, color = if (progress.finished) status.success else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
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
    val active = progress.state == PlanMedState.ONGOING || progress.state == PlanMedState.PERMANENT
    val (left, leftColor: Color) =
        when (progress.state) {
            PlanMedState.ONGOING -> {
                val days = progress.daysLeft ?: 0
                pluralStringResource(R.plurals.plans_med_left, days, days) to (if (days <= 2) status.warning else MaterialTheme.colorScheme.onSurfaceVariant)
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
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        PillBadge(colorIndex = med.colorIndex, form = med.form, icon = med.icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(med.displayName(), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (active && med.times.isNotEmpty()) {
                Text(
                    stringResource(R.string.plans_card_today, Quantities.withUnit(progress.currentAmount, med.form), PlanDrafts.timesText(med.times)),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (med.instructions.isNotBlank() && active) {
                Text(med.instructions, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(left, style = MaterialTheme.typography.bodyMedium, color = leftColor)
            progress.nextStep?.let { step ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.TrendingDown, contentDescription = null, tint = status.warning, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.plans_card_change, Dates.long(step.from), Quantities.withUnit(step.amount, med.form)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = status.warning,
                    )
                }
            }
        }
    }
}
