package com.dosana.app.ui.health

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.billing.ProFeature
import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.data.db.Severity
import com.dosana.app.data.db.SideEffect
import com.dosana.app.domain.Dates
import com.dosana.app.domain.Health
import com.dosana.app.domain.HealthLevel
import com.dosana.app.domain.Patterns
import com.dosana.app.domain.Trend
import com.dosana.app.domain.label
import com.dosana.app.ui.LocalNavActions
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.ChartSeries
import com.dosana.app.ui.components.ChoiceSegments
import com.dosana.app.ui.components.EmptyState
import com.dosana.app.ui.components.FitText
import com.dosana.app.ui.components.LineChart
import com.dosana.app.ui.components.NoticeCard
import com.dosana.app.ui.components.ScreenHeader
import com.dosana.app.ui.components.SectionTitle
import com.dosana.app.ui.components.StatusPill
import com.dosana.app.ui.profiles.ProfileSwitcherButton
import com.dosana.app.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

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
fun levelColor(level: HealthLevel?): Color =
    when (level) {
        null, HealthLevel.NORMAL -> AppTheme.status.success
        HealthLevel.ELEVATED, HealthLevel.LOW -> AppTheme.status.warning
        HealthLevel.HIGH, HealthLevel.CRITICAL -> MaterialTheme.colorScheme.error
    }

private enum class HealthTab { SYMPTOMS, JOURNAL, VITALS }

@Composable
fun HealthScreen() {
    val container = appContainer()
    val vm: HealthViewModel = viewModel { HealthViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val pro by container.pro.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(HealthTab.SYMPTOMS) }
    var addingSymptom by rememberSaveable { mutableStateOf(false) }
    var addingMeasurement by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<SideEffect?>(null) }
    val insights = pro.isPro || container.pro.has(ProFeature.HEALTH_INSIGHTS)

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            when (tab) {
                HealthTab.SYMPTOMS ->
                    ExtendedFloatingActionButton(
                        onClick = { addingSymptom = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.health_add_symptom)) },
                    )
                HealthTab.VITALS ->
                    ExtendedFloatingActionButton(
                        onClick = { addingMeasurement = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.health_add_measurement)) },
                    )
                HealthTab.JOURNAL -> Unit
            }
        },
    ) { inner ->
        LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                ScreenHeader(title = stringResource(R.string.health_title), subtitle = stringResource(R.string.health_subtitle)) { ProfileSwitcherButton() }
            }
            item {
                ChoiceSegments(
                    options = HealthTab.entries,
                    selected = tab,
                    onSelect = { tab = it },
                    label = {
                        when (it) {
                            HealthTab.SYMPTOMS -> stringResource(R.string.health_tab_symptoms)
                            HealthTab.JOURNAL -> stringResource(R.string.health_tab_journal)
                            HealthTab.VITALS -> stringResource(R.string.health_tab_vitals)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            when (tab) {
                HealthTab.SYMPTOMS -> symptoms(state, insights, vm.zone, onDelete = { toDelete = it }, onEnd = vm::endEffect, photo = vm::photoFile)
                HealthTab.JOURNAL -> item { Journal(state, onSave = vm::saveCheckIn) }
                HealthTab.VITALS -> vitals(state, insights, onDelete = vm::deleteMeasurement)
            }
        }
    }

    if (addingSymptom) {
        AddSymptomSheet(
            medications = state.medications,
            profileId = state.profileId,
            onPickPhoto = { uri -> vm.importPhoto(uri) },
            photoFile = vm::photoFile,
            onDismiss = { addingSymptom = false },
            onSave = {
                vm.saveEffect(it)
                addingSymptom = false
            },
        )
    }
    if (addingMeasurement) {
        AddMeasurementSheet(
            profileId = state.profileId,
            units = state.units,
            onDismiss = { addingMeasurement = false },
            onSave = {
                vm.addMeasurement(it)
                addingMeasurement = false
            },
        )
    }
    toDelete?.let { effect ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.health_delete_title)) },
            text = { Text(stringResource(R.string.health_delete_body, effect.symptom)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteEffect(effect.id)
                    toDelete = null
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

// ---------------------------------------------------------------- Síntomas

private fun LazyListScope.symptoms(
    state: HealthUiState,
    insights: Boolean,
    zone: ZoneId,
    onDelete: (SideEffect) -> Unit,
    onEnd: (Long) -> Unit,
    photo: (String) -> java.io.File,
) {
    item { SeveritySummary(state.last30, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
    if (state.patterns.isNotEmpty() || (!insights && state.effects.size >= 3)) {
        item { PatternsCard(state, insights, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
    }
    if (!state.loading && state.groups.isEmpty()) {
        item {
            EmptyState(
                icon = Icons.Rounded.Healing,
                title = stringResource(R.string.health_empty_symptoms_title),
                message = stringResource(R.string.health_empty_symptoms_body),
            )
        }
    }
    state.groups.forEach { (date, effects) ->
        item(key = "d$date") { SectionTitle(Dates.relativeDay(date, state.today), modifier = Modifier.padding(top = 8.dp)) }
        items(effects, key = { it.id }) { effect ->
            SymptomCard(
                effect = effect,
                zone = zone,
                photo = photo,
                onDelete = { onDelete(effect) },
                onEnd = { onEnd(effect.id) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp).animateItem(),
            )
        }
    }
}

@Composable
private fun SeveritySummary(counts: Map<Severity, Int>, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.health_last30), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Severity.entries.forEach { severity ->
                    val colors = severityColors(severity)
                    Surface(color = colors.container, contentColor = colors.content, shape = MaterialTheme.shapes.medium, modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${counts[severity] ?: 0}", style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                            FitText(severity.label(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PatternsCard(state: HealthUiState, insights: Boolean, modifier: Modifier = Modifier) {
    val nav = LocalNavActions.current
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (insights) Icons.Rounded.Insights else Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.health_patterns_title), style = MaterialTheme.typography.titleSmall)
            }
            if (insights) {
                state.patterns.take(3).forEach { p ->
                    Text(
                        "• " + stringResource(R.string.health_pattern_item, p.symptom, p.afterDose, p.occurrences, p.windowHours, p.medicationNames()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(stringResource(R.string.health_patterns_note), style = MaterialTheme.typography.bodySmall)
            } else {
                Text(stringResource(R.string.health_patterns_locked), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = nav.openPro) { Text(stringResource(R.string.health_unlock)) }
            }
        }
    }
}

@Composable
private fun SymptomCard(
    effect: SideEffect,
    zone: ZoneId,
    photo: (String) -> java.io.File,
    onDelete: () -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = severityColors(effect.severity)
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Surface(color = colors.accent, shape = MaterialTheme.shapes.small, modifier = Modifier.size(width = 6.dp, height = 44.dp)) {}
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(effect.symptom, style = MaterialTheme.typography.titleMedium)
                    StatusPill("${effect.severity.label()} · ${effect.effectiveIntensity}/10", colors.container, colors.content)
                }
                val time = Dates.time(effect.occurredAt.atZone(zone).toLocalTime())
                val details =
                    listOfNotNull(
                        time,
                        effect.medicationName?.let { stringResource(R.string.health_after_med, it) },
                        effect.bodyArea.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val duration = Patterns.duration(effect)
                if (duration != null) {
                    Text(stringResource(R.string.health_lasted, Patterns.formatDuration(duration)), style = MaterialTheme.typography.labelMedium)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(stringResource(R.string.health_ongoing), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        TextButton(onClick = onEnd) { Text(stringResource(R.string.health_it_ended)) }
                    }
                }
                if (effect.relief.isNotBlank()) Text(stringResource(R.string.health_relief, effect.relief), style = MaterialTheme.typography.bodySmall)
                if (effect.notes.isNotBlank()) Text(effect.notes, style = MaterialTheme.typography.bodyMedium)
                effect.photoFile?.let { name -> PhotoThumb(photo(name), Modifier.padding(top = 4.dp)) }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.action_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Miniatura de una foto interna, decodificada en segundo plano y reducida. */
@Composable
fun PhotoThumb(file: java.io.File, modifier: Modifier = Modifier) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, file) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.path, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 480) sample *= 2
                    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                }.getOrNull()
            }
    }
    bitmap?.let {
        Image(
            it.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(96.dp).clip(MaterialTheme.shapes.medium),
        )
    }
}

// ---------------------------------------------------------------- Diario

private val faces = listOf("😞", "🙁", "😐", "🙂", "😄")

@Composable
private fun Journal(state: HealthUiState, onSave: (CheckIn) -> Unit) {
    val existing = state.todayCheckIn
    var draft by remember(state.profileId, state.today, existing == null) {
        mutableStateOf(existing ?: CheckIn(profileId = state.profileId, date = state.today))
    }
    LaunchedEffect(existing) { if (existing != null) draft = existing }
    fun update(change: CheckIn) {
        draft = change
        onSave(change)
    }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.journal_today), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (existing != null) {
                        StatusPill(stringResource(R.string.journal_saved), AppTheme.status.successContainer, AppTheme.status.onSuccessContainer)
                    }
                }
                ScaleRow(stringResource(R.string.journal_mood), draft.mood) { update(draft.copy(mood = it)) }
                ScaleRow(stringResource(R.string.journal_energy), draft.energy) { update(draft.copy(energy = it)) }
                ScaleRow(stringResource(R.string.journal_sleep), draft.sleep) { update(draft.copy(sleep = it)) }
                Text(stringResource(R.string.journal_pain, draft.pain ?: 0), style = MaterialTheme.typography.bodyLarge)
                Slider(
                    value = (draft.pain ?: 0).toFloat(),
                    onValueChange = { draft = draft.copy(pain = it.toInt()) },
                    onValueChangeFinished = { onSave(draft) },
                    valueRange = 0f..10f,
                    steps = 9,
                )
                OutlinedTextField(
                    value = draft.note,
                    onValueChange = { draft = draft.copy(note = it) },
                    label = { Text(stringResource(R.string.journal_note)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (draft.note != (existing?.note ?: "")) {
                    FilledTonalButton(onClick = { onSave(draft) }, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.action_save)) }
                }
            }
        }
        Trends(state)
    }
}

@Composable
private fun ScaleRow(label: String, value: Int?, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            faces.forEachIndexed { index, face ->
                val score = index + 1
                val selected = value == score
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable { onPick(score) },
                ) {
                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(face, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun Trends(state: HealthUiState) {
    val days = (13 downTo 0).map { state.today.minusDays(it.toLong()) }
    val byDate = state.checkIns.associateBy { it.date }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.journal_trends), style = MaterialTheme.typography.titleSmall)
            if (state.checkIns.size < 2) {
                Text(stringResource(R.string.journal_no_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            val scheme = MaterialTheme.colorScheme
            listOf(
                Triple(stringResource(R.string.journal_mood), scheme.primary) { c: CheckIn -> c.mood },
                Triple(stringResource(R.string.journal_energy), AppTheme.status.warning) { c: CheckIn -> c.energy },
                Triple(stringResource(R.string.journal_sleep), scheme.tertiary) { c: CheckIn -> c.sleep },
            ).forEach { (label, color, selector) ->
                TrendRow(label, Patterns.trend(state.checkIns, state.today, selector), pain = false)
                LineChart(
                    listOf(ChartSeries(days.map { d -> byDate[d]?.let(selector)?.toFloat() }, color)),
                    height = 64.dp,
                    minValue = 1f,
                    maxValue = 5f,
                    tooltip = { i -> byDate[days[i]]?.let(selector)?.let { "${Dates.short(days[i])} · $it/5" } },
                )
            }
            TrendRow(stringResource(R.string.journal_pain, 0).substringBefore(":"), Patterns.trend(state.checkIns, state.today) { it.pain }, pain = true)
            LineChart(
                listOf(ChartSeries(days.map { d -> byDate[d]?.pain?.toFloat() }, scheme.error)),
                height = 64.dp,
                minValue = 0f,
                maxValue = 10f,
                tooltip = { i -> byDate[days[i]]?.pain?.let { "${Dates.short(days[i])} · $it/10" } },
            )
        }
    }
}

@Composable
private fun TrendRow(label: String, trend: Trend?, pain: Boolean) {
    // Si la etiqueta y la tendencia no caben juntas, la tendencia baja de línea (sin partir palabras).
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        if (trend != null) {
            val good = if (pain) trend == Trend.DOWN else trend == Trend.UP
            val bad = if (pain) trend == Trend.UP else trend == Trend.DOWN
            val icon =
                when (trend) {
                    Trend.UP -> Icons.AutoMirrored.Rounded.TrendingUp
                    Trend.DOWN -> Icons.AutoMirrored.Rounded.TrendingDown
                    Trend.STABLE -> Icons.AutoMirrored.Rounded.TrendingFlat
                }
            val color =
                when {
                    good -> AppTheme.status.success
                    bad -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            val text =
                when {
                    pain && trend == Trend.UP -> stringResource(R.string.journal_trend_pain_up)
                    pain && trend == Trend.DOWN -> stringResource(R.string.journal_trend_pain_down)
                    trend == Trend.UP -> stringResource(R.string.journal_trend_up)
                    trend == Trend.DOWN -> stringResource(R.string.journal_trend_down)
                    else -> stringResource(R.string.journal_trend_stable)
                }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(text, style = MaterialTheme.typography.labelSmall, color = color)
            }
        }
    }
}

// ---------------------------------------------------------------- Mediciones

private fun LazyListScope.vitals(state: HealthUiState, insights: Boolean, onDelete: (Long) -> Unit) {
    if (!state.loading && state.measurements.isEmpty()) {
        item {
            EmptyState(icon = Icons.Rounded.MonitorHeart, title = stringResource(R.string.vitals_empty_title), message = stringResource(R.string.vitals_empty_body))
        }
        return
    }
    // Solo alerta si el valor más reciente de algún tipo es crítico.
    val critical =
        state.measurements.groupBy { it.type }.values
            .mapNotNull { list -> list.maxByOrNull { it.takenAt } }
            .firstOrNull { Health.assess(it) == HealthLevel.CRITICAL }
    if (critical != null) {
        item {
            val context = LocalContext.current
            NoticeCard(
                icon = Icons.Rounded.LocalHospital,
                title = stringResource(R.string.vitals_critical_title),
                message = "${critical.type.label()}: ${Health.format(critical, state.units)}. " + stringResource(R.string.vitals_critical_body),
                container = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                action = { TextButton(onClick = { Emergency.dial(context) }) { Text(stringResource(R.string.symptom_call, Emergency.number())) } },
            )
        }
    }
    val byType = state.measurements.groupBy { it.type }
    MeasurementType.entries.filter { it in byType }.forEach { type ->
        item(key = "type_$type") {
            MeasurementCard(type, byType.getValue(type), state, insights, onDelete, Modifier.padding(horizontal = 16.dp, vertical = 6.dp).animateItem())
        }
    }
    item {
        Text(
            stringResource(R.string.vitals_reference),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun MeasurementCard(
    type: MeasurementType,
    list: List<Measurement>,
    state: HealthUiState,
    insights: Boolean,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nav = LocalNavActions.current
    val zone = ZoneId.systemDefault()
    val sorted = list.sortedBy { it.takenAt }
    val latest = sorted.last()
    val level = Health.assess(latest)
    var expanded by rememberSaveable(type) { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth().clickable { expanded = !expanded }) {
        Column(Modifier.padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(type.label(), style = MaterialTheme.typography.titleMedium)
                    Text(
                        pluralStringResource(R.plurals.vitals_readings, list.size, list.size) + " · " + Dates.relativeDay(latest.takenAt.atZone(zone).toLocalDate(), state.today),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Health.format(latest, state.units), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    level?.let {
                        val color = levelColor(it)
                        StatusPill(Health.levelLabel(it, type), color.copy(alpha = 0.18f), color)
                    }
                }
            }
            if (sorted.size >= 2) {
                if (insights) {
                    val recent = sorted.takeLast(30)
                    val main = ChartSeries(recent.map { Health.toDisplay(type, it.value, state.units).toFloat() }, MaterialTheme.colorScheme.primary)
                    val second = recent.mapNotNull { it.value2 }.takeIf { it.size == recent.size }?.let { values -> ChartSeries(values.map { it.toFloat() }, MaterialTheme.colorScheme.tertiary) }
                    val bands =
                        when (type) {
                            MeasurementType.BLOOD_PRESSURE -> listOf(60f to 80f, 90f to 120f)
                            MeasurementType.GLUCOSE -> listOf(Health.toDisplay(type, 70.0, state.units).toFloat() to Health.toDisplay(type, 140.0, state.units).toFloat())
                            MeasurementType.OXYGEN -> listOf(95f to 100f)
                            MeasurementType.HEART_RATE -> listOf(60f to 100f)
                            else -> emptyList()
                        }
                    LineChart(
                        listOfNotNull(main, second),
                        bands = bands,
                        tooltip = { i ->
                            recent.getOrNull(i)?.let { m ->
                                val at = m.takenAt.atZone(zone)
                                "${Dates.short(at.toLocalDate())} ${Dates.time(at.toLocalTime())} · ${Health.format(m, state.units)}"
                            }
                        },
                    )
                } else {
                    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = nav.openPro).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.vitals_chart_locked), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
            if (expanded) {
                sorted.takeLast(10).reversed().forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val at = m.takenAt.atZone(zone)
                        Text("${Dates.short(at.toLocalDate())} ${Dates.time(at.toLocalTime())}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(110.dp))
                        Text(
                            Health.format(m, state.units) + (m.context.takeIf { it != com.dosana.app.data.db.MeasureContext.NONE }?.let { " · ${it.label()}" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = levelColor(Health.assess(m)),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onDelete(m.id) }) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.measure_delete), Modifier.size(20.dp)) }
                    }
                }
            }
        }
    }
}
