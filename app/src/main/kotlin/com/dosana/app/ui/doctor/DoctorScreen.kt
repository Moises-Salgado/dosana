package com.dosana.app.ui.doctor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosana.app.R
import com.dosana.app.billing.ProFeature
import com.dosana.app.data.db.Severity
import com.dosana.app.domain.AdherenceTrend
import com.dosana.app.domain.ClinicalReport
import com.dosana.app.domain.Dates
import com.dosana.app.domain.Health
import com.dosana.app.domain.HealthUnits
import com.dosana.app.domain.Quantities
import com.dosana.app.domain.StockLevel
import com.dosana.app.domain.TrendUnit
import com.dosana.app.domain.displayName
import com.dosana.app.domain.frequencyText
import com.dosana.app.domain.label
import com.dosana.app.domain.scheduleSummary
import com.dosana.app.ui.ExternalActions
import com.dosana.app.ui.LocalNavActions
import com.dosana.app.ui.appContainer
import com.dosana.app.ui.components.FitText
import com.dosana.app.ui.components.NoticeCard
import com.dosana.app.ui.components.PillBadge
import com.dosana.app.ui.components.ScreenHeader
import com.dosana.app.ui.health.severityColors
import com.dosana.app.ui.profiles.ProfileSwitcherButton
import com.dosana.app.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@Composable
fun DoctorScreen(onOpenSettings: () -> Unit) {
    val container = appContainer()
    val vm: DoctorViewModel = viewModel { DoctorViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val pro by container.pro.state.collectAsStateWithLifecycle()
    val report = state.report
    var pickingRange by rememberSaveable { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            ScreenHeader(title = stringResource(R.string.doctor_title), subtitle = stringResource(R.string.doctor_subtitle)) { ProfileSwitcherButton() }
        }
        item {
            PeriodCard(state.period, onPreset = vm::setPreset, onCustom = { pickingRange = true }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (state.profile.name.isBlank() || state.profile.birthDate == null) {
            item {
                NoticeCard(
                    icon = Icons.Rounded.Badge,
                    title = stringResource(R.string.profile_notice_title),
                    message = stringResource(R.string.profile_notice_body),
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    action = { TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.action_complete)) } },
                )
            }
        }
        if (report != null) {
            item { ShareActions(state, report, withCharts = pro.isPro || container.pro.has(ProFeature.PDF_CHARTS)) }
            item { ReportDocument(report, state.units, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        }
    }

    if (pickingRange) {
        RangePickerDialog(
            initialFrom = state.period.from,
            initialTo = state.period.to,
            today = vm.today(),
            onDismiss = { pickingRange = false },
            onConfirm = { from, to ->
                vm.setCustom(from, to)
                pickingRange = false
            },
        )
    }
}

@Composable
private fun PeriodCard(period: ReportPeriod, onPreset: (PeriodPreset) -> Unit, onCustom: () -> Unit, modifier: Modifier = Modifier) {
    val days = ChronoUnit.DAYS.between(period.from, period.to).toInt() + 1
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.period_title, Dates.dayCount(days)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AnimatedContent(
                        targetState = Dates.range(period.from, period.to),
                        transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(120)) },
                        label = "periodText",
                    ) { text -> Text(text, style = MaterialTheme.typography.titleMedium) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PeriodPreset.entries.forEach { preset ->
                    FilterChip(selected = period.preset == preset, onClick = { onPreset(preset) }, label = { Text(stringResource(preset.label), maxLines = 1) })
                }
                FilterChip(
                    selected = period.preset == null,
                    onClick = onCustom,
                    label = { Text(stringResource(R.string.period_custom), maxLines = 1) },
                    leadingIcon = { Icon(Icons.Rounded.EditCalendar, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
                )
            }
        }
    }
}

@Composable
private fun ShareActions(state: DoctorUiState, report: ClinicalReport, withCharts: Boolean) {
    val context = LocalContext.current
    val text = state.text
    val profile = state.profile
    val subject = if (profile.name.isBlank()) stringResource(R.string.report_subject) else stringResource(R.string.report_subject_for, profile.name)
    val pdfError = stringResource(R.string.pdf_error)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { ExternalActions.whatsApp(context, text, profile.doctorPhone) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                FitText(stringResource(R.string.share_whatsapp), style = MaterialTheme.typography.labelLarge)
            }
            FilledTonalButton(
                onClick = { ExternalActions.email(context, profile.doctorEmail.ifBlank { null }, subject, text.replace("*", "").replace("_", "")) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                FitText(stringResource(R.string.share_email), style = MaterialTheme.typography.labelLarge)
            }
        }
        // Tres botones por fila: menos relleno lateral para que el texto no se parta en pantallas angostas.
        val compact = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { ExternalActions.copy(context, subject, text) }, modifier = Modifier.weight(1f), contentPadding = compact) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                FitText(stringResource(R.string.share_copy), style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        val file =
                            ReportPdf.create(
                                context = context,
                                report = report,
                                reportText = text,
                                measurements = if (withCharts) state.measurements else emptyList(),
                                units = state.units,
                                withCharts = withCharts,
                                fileStem = ReportPdf.fileStem(profile.name, report.to),
                            )
                        ReportPdf.share(context, file, subject)
                    }.onFailure { ExternalActions.toast(context, pdfError) }
                },
                modifier = Modifier.weight(1f),
                contentPadding = compact,
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                FitText(stringResource(R.string.share_pdf), style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(onClick = { ExternalActions.shareText(context, text, subject) }, modifier = Modifier.weight(1f), contentPadding = compact) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                FitText(stringResource(R.string.share_more), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (!withCharts) {
            val nav = LocalNavActions.current
            TextButton(onClick = nav.openPro, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.pdf_charts_pro), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Vista previa de la ficha con aspecto de documento clínico. */
@Composable
private fun ReportDocument(report: ClinicalReport, units: HealthUnits, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val zone = ZoneId.systemDefault()
    val today = report.generatedAt.toLocalDate()
    var section = 0
    fun numbered(title: String): String {
        section++
        return "$section. $title"
    }
    Surface(color = scheme.surfaceContainerLowest, shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, scheme.outlineVariant), modifier = modifier.fillMaxWidth()) {
        Column {
            Box(Modifier.fillMaxWidth().background(scheme.primary).padding(horizontal = 18.dp, vertical = 16.dp)) {
                Column {
                    Text(stringResource(R.string.doc_title), style = MaterialTheme.typography.titleMedium, color = scheme.onPrimary)
                    Text(
                        stringResource(R.string.doc_period, Dates.full(report.from), Dates.full(report.to), Dates.full(today)),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onPrimary.copy(alpha = 0.85f),
                    )
                }
            }
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val p = report.profile
                DocSection(stringResource(R.string.doc_patient)) {
                    Field(stringResource(R.string.doc_name), p.name.ifBlank { "—" })
                    Field(stringResource(R.string.doc_age), p.age(today)?.let { pluralStringResource(R.plurals.doc_years, it, it) } ?: "—")
                    Field(stringResource(R.string.doc_conditions), p.conditions.ifBlank { "—" })
                    Field(stringResource(R.string.doc_allergies), p.allergies.ifBlank { stringResource(R.string.doc_none_reported) })
                    if (p.doctorName.isNotBlank()) Field(stringResource(R.string.doc_physician), p.doctorName)
                }

                DocSection(numbered(stringResource(R.string.doc_treatment, report.medications.size))) {
                    if (report.medications.isEmpty()) Text(stringResource(R.string.doc_no_meds), style = MaterialTheme.typography.bodyMedium)
                    report.medications.forEach { med ->
                        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 4.dp)) {
                            PillBadge(med.colorIndex, med.form, med.icon, size = 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(med.displayName(), style = MaterialTheme.typography.titleSmall)
                                val extra = listOfNotNull(med.frequencyText(), med.instructions.takeIf { it.isNotBlank() })
                                Text((listOf(med.scheduleSummary()) + extra).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                DocSection(numbered(stringResource(R.string.doc_adherence))) {
                    val o = report.overall
                    if (o.expected == 0) {
                        Text(stringResource(R.string.doc_no_doses), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${o.percent} %", style = MaterialTheme.typography.headlineMedium, color = adherenceColor(o.percent))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                stringResource(R.string.doc_adherence_detail, o.taken, o.expected, o.skipped, o.missed),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        Text(
                            stringResource(if (report.trend.unit == TrendUnit.WEEK) R.string.doc_weekly else R.string.doc_monthly),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        TrendBars(report.trend)
                        Spacer(Modifier.height(6.dp))
                        report.perMedication.forEach { m ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(m.medication.displayName(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(m.stats.percent?.let { "$it %" } ?: "—", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = adherenceColor(m.stats.percent))
                            }
                        }
                    }
                    if (report.asNeeded.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.doc_prn), style = MaterialTheme.typography.labelLarge)
                        report.asNeeded.forEach { use ->
                            Text(
                                pluralStringResource(R.plurals.doc_prn_item, use.doses, use.medication.displayName(), use.doses) + " (${Quantities.withUnit(use.amount, use.medication.form)})",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                DocSection(numbered(stringResource(R.string.doc_effects, report.effects.size))) {
                    if (report.effects.isEmpty()) {
                        Text(stringResource(R.string.doc_no_effects), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Severity.entries.forEach { s ->
                                val colors = severityColors(s)
                                Surface(color = colors.container, contentColor = colors.content, shape = RoundedCornerShape(50)) {
                                    Text("${report.severityCounts[s]} ${s.label().lowercase()}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        report.effects.take(12).forEach { e ->
                            val at = e.occurredAt.atZone(zone)
                            Text(
                                "${Dates.dayMonth(at.toLocalDate())} ${Dates.time(at.toLocalTime())} — ${e.symptom} (${e.severity.label()}, ${e.effectiveIntensity}/10)" +
                                    (e.medicationName?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (report.effects.size > 12) {
                            Text(stringResource(R.string.doc_more_effects, report.effects.size - 12), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        if (report.patterns.isNotEmpty()) {
                            Text(stringResource(R.string.doc_patterns), style = MaterialTheme.typography.labelLarge)
                            report.patterns.forEach { pat ->
                                Text(
                                    stringResource(R.string.health_pattern_item, pat.symptom, pat.afterDose, pat.occurrences, pat.windowHours, pat.medicationNames()),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }

                if (report.measurements.isNotEmpty()) {
                    DocSection(numbered(stringResource(R.string.doc_measurements))) {
                        report.measurements.forEach { s ->
                            val avg =
                                if (s.average2 != null) {
                                    "${Health.formatValue(s.type, s.average, units)}/${Health.formatValue(s.type, s.average2, units)}"
                                } else {
                                    Health.formatValue(s.type, s.average, units)
                                }
                            Text(s.type.label(), style = MaterialTheme.typography.titleSmall)
                            Text(
                                pluralStringResource(R.plurals.doc_measure_item, s.count, s.count, "$avg ${Health.unit(s.type, units)}", Health.format(s.latest, units)),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                val ci = report.checkIns
                if (ci.days > 0) {
                    DocSection(numbered(stringResource(R.string.doc_wellbeing))) {
                        val parts =
                            listOfNotNull(
                                pluralStringResource(R.plurals.doc_wellbeing_item, ci.days, ci.days),
                                ci.mood?.let { "${stringResource(R.string.journal_mood)} ${Quantities.format(Math.round(it * 10) / 10.0)}/5" },
                                ci.energy?.let { "${stringResource(R.string.journal_energy)} ${Quantities.format(Math.round(it * 10) / 10.0)}/5" },
                                ci.sleep?.let { "${stringResource(R.string.journal_sleep)} ${Quantities.format(Math.round(it * 10) / 10.0)}/5" },
                                ci.pain?.let { "${stringResource(R.string.journal_pain, 0).substringBefore(":")} ${Quantities.format(Math.round(it * 10) / 10.0)}/10" },
                            )
                        Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (report.stockAlerts.isNotEmpty()) {
                    DocSection(numbered(stringResource(R.string.doc_notes))) {
                        report.stockAlerts.forEach { (med, status) ->
                            val detail =
                                if (status.level == StockLevel.OUT) stringResource(R.string.doc_out_of_stock) else stringResource(R.string.doc_stock_days, Dates.dayCount(status.daysLeft ?: 0))
                            Text("${med.displayName()}: $detail", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant)
                Text(stringResource(R.string.doc_disclaimer), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DocSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Spacer(Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun Field(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(118.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun adherenceColor(percent: Int?): Color =
    when {
        percent == null -> MaterialTheme.colorScheme.onSurfaceVariant
        percent >= 80 -> AppTheme.status.success
        percent >= 50 -> AppTheme.status.warning
        else -> MaterialTheme.colorScheme.error
    }

@Composable
private fun TrendBars(trend: AdherenceTrend) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val periods = trend.periods
    // Las barras crecen desde cero cada vez que cambia el periodo.
    val grow = remember(trend) { Animatable(0f) }
    LaunchedEffect(trend) { grow.animateTo(1f, tween(durationMillis = 800, easing = FastOutSlowInEasing)) }
    Row(
        Modifier.fillMaxWidth().height(132.dp).padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(if (periods.size > 8) 3.dp else 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        periods.forEach { period ->
            val pct = period.stats.percent
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                FitText(pct?.let { "$it%" } ?: "—", style = MaterialTheme.typography.labelSmall, color = adherenceColor(pct), minFontSize = 7.sp)
                Spacer(Modifier.height(2.dp))
                Box(Modifier.weight(1f).fillMaxWidth(0.72f).clip(RoundedCornerShape(6.dp)).background(track), contentAlignment = Alignment.BottomCenter) {
                    val fraction = (pct ?: 0) / 100f * grow.value
                    if (fraction > 0f) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(fraction).clip(RoundedCornerShape(6.dp)).background(adherenceColor(pct)))
                    }
                }
                Spacer(Modifier.height(2.dp))
                FitText(
                    if (trend.unit == TrendUnit.WEEK) Dates.dayMonth(period.from) else Dates.monthShort(period.from),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minFontSize = 7.sp,
                )
            }
        }
    }
}

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** Calendario de rango a pantalla completa (el formato que recomienda Material 3 para rangos). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangePickerDialog(
    initialFrom: LocalDate,
    initialTo: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit,
) {
    val todayMillis = today.toUtcMillis()
    val state =
        rememberDateRangePickerState(
            initialSelectedStartDateMillis = initialFrom.toUtcMillis(),
            initialSelectedEndDateMillis = initialTo.toUtcMillis(),
            initialDisplayedMonthMillis = initialTo.toUtcMillis(),
            yearRange = (today.year - 10)..today.year,
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayMillis

                    override fun isSelectableYear(year: Int): Boolean = year <= today.year
                },
        )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close)) }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            val start = state.selectedStartDateMillis?.toUtcDate() ?: return@TextButton
                            onConfirm(start, state.selectedEndDateMillis?.toUtcDate() ?: start)
                        },
                        enabled = state.selectedStartDateMillis != null,
                    ) { Text(stringResource(R.string.action_apply)) }
                }
                DateRangePicker(
                    state = state,
                    modifier = Modifier.weight(1f),
                    title = {
                        Text(stringResource(R.string.period_dialog_title), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 8.dp))
                    },
                    // Encabezado propio: corto, en el idioma de la app y diciendo qué falta elegir.
                    headline = {
                        val start = state.selectedStartDateMillis?.toUtcDate()
                        val end = state.selectedEndDateMillis?.toUtcDate()
                        val text =
                            when {
                                start == null -> stringResource(R.string.range_pick_start)
                                end == null -> stringResource(R.string.range_pick_end, Dates.shortWithYear(start))
                                else -> Dates.range(start, end) + " · " + Dates.dayCount(ChronoUnit.DAYS.between(start, end).toInt() + 1)
                            }
                        Text(text, style = MaterialTheme.typography.titleLarge, maxLines = 2, modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp))
                    },
                )
            }
        }
    }
}
