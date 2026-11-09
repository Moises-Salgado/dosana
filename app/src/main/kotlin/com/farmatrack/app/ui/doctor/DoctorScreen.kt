package com.farmatrack.app.ui.doctor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farmatrack.app.data.db.Severity
import com.farmatrack.app.domain.ClinicalReport
import com.farmatrack.app.domain.Dates
import com.farmatrack.app.domain.ReportBuilder
import com.farmatrack.app.domain.StockLevel
import com.farmatrack.app.domain.displayName
import com.farmatrack.app.domain.scheduleSummary
import com.farmatrack.app.ui.ExternalActions
import com.farmatrack.app.ui.appContainer
import com.farmatrack.app.ui.components.NoticeCard
import com.farmatrack.app.ui.components.PillBadge
import com.farmatrack.app.ui.components.ScreenHeader
import com.farmatrack.app.ui.effects.severityColors
import com.farmatrack.app.ui.theme.AppTheme
import java.time.ZoneId

@Composable
fun DoctorScreen(onOpenSettings: () -> Unit) {
    val container = appContainer()
    val vm: DoctorViewModel = viewModel { DoctorViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val report = state.report

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { ScreenHeader(title = "Reporte médico", subtitle = "Ficha clínica lista para tu consulta") }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                listOf(2, 4, 8).forEachIndexed { index, w ->
                    SegmentedButton(
                        selected = state.weeks == w,
                        onClick = { vm.setWeeks(w) },
                        shape = SegmentedButtonDefaults.itemShape(index, 3),
                    ) { Text("$w semanas") }
                }
            }
        }
        if (state.profile.name.isBlank() || state.profile.birthDate == null) {
            item {
                NoticeCard(
                    icon = Icons.Rounded.Badge,
                    title = "Completa tus datos de paciente",
                    message = "Nombre, edad, alergias y tu médico aparecerán en la ficha.",
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    action = { TextButton(onClick = onOpenSettings) { Text("Completar") } },
                )
            }
        }
        if (report != null) {
            item { ShareActions(state.text, state.profile.doctorPhone, state.profile.doctorEmail, state.profile.name, report) }
            item { ReportDocument(report, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        }
    }
}

@Composable
private fun ShareActions(
    text: String,
    doctorPhone: String,
    doctorEmail: String,
    patientName: String,
    report: ClinicalReport,
) {
    val context = LocalContext.current
    val subject = "Ficha clínica de tratamiento" + (patientName.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { ExternalActions.whatsApp(context, text, doctorPhone) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("WhatsApp")
            }
            FilledTonalButton(
                onClick = { ExternalActions.email(context, doctorEmail.ifBlank { null }, subject, text.replace("*", "").replace("_", "")) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Correo")
            }
        }
        // Tres botones por fila: menos relleno lateral para que el texto no se parta en pantallas angostas.
        val compact = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { ExternalActions.copy(context, "Ficha clínica", text) },
                modifier = Modifier.weight(1f),
                contentPadding = compact,
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copiar", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        val file = ReportPdf.create(context, text, ReportPdf.fileStem(patientName, report.to))
                        ReportPdf.share(context, file)
                    }.onFailure { ExternalActions.toast(context, "No se pudo crear el PDF.") }
                },
                modifier = Modifier.weight(1f),
                contentPadding = compact,
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("PDF", maxLines = 1)
            }
            OutlinedButton(
                onClick = { ExternalActions.shareText(context, text, subject) },
                modifier = Modifier.weight(1f),
                contentPadding = compact,
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Más", maxLines = 1)
            }
        }
    }
}

/** Vista previa de la ficha con aspecto de documento clínico. */
@Composable
private fun ReportDocument(report: ClinicalReport, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val zone = ZoneId.systemDefault()
    val today = report.generatedAt.toLocalDate()
    Surface(
        color = scheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().background(scheme.primary).padding(horizontal = 18.dp, vertical = 16.dp)) {
                Column {
                    Text("FICHA CLÍNICA DE TRATAMIENTO", style = MaterialTheme.typography.titleMedium, color = scheme.onPrimary)
                    Text(
                        "Periodo ${Dates.full(report.from)} – ${Dates.full(report.to)} · emitida ${Dates.full(today)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onPrimary.copy(alpha = 0.85f),
                    )
                }
            }
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val p = report.profile
                DocSection("Paciente") {
                    Field("Nombre", p.name.ifBlank { "—" })
                    Field("Edad", p.age(today)?.let { "$it años" } ?: "—")
                    Field("Condiciones", p.conditions.ifBlank { "—" })
                    Field("Alergias", p.allergies.ifBlank { "No informadas" })
                    if (p.doctorName.isNotBlank()) Field("Médico tratante", p.doctorName)
                }

                DocSection("1. Tratamiento activo (${report.medications.size})") {
                    if (report.medications.isEmpty()) Text("Sin medicamentos activos.", style = MaterialTheme.typography.bodyMedium)
                    report.medications.forEach { med ->
                        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 4.dp)) {
                            PillBadge(med.colorIndex, med.form, size = 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(med.displayName(), style = MaterialTheme.typography.titleSmall)
                                val extra = listOfNotNull(ReportBuilder.frequencyText(med), med.instructions.takeIf { it.isNotBlank() })
                                Text(
                                    (listOf(med.scheduleSummary()) + extra).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                DocSection("2. Adherencia") {
                    val o = report.overall
                    if (o.expected == 0) {
                        Text("Sin tomas programadas en el periodo.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${o.percent} %", style = MaterialTheme.typography.headlineMedium, color = adherenceColor(o.percent))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "${o.taken} de ${o.expected} tomas · ${o.skipped} omitidas · ${o.missed} sin registro",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        WeeklyBars(report)
                        Spacer(Modifier.height(6.dp))
                        report.perMedication.forEach { m ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(m.medication.displayName(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    m.stats.percent?.let { "$it %" } ?: "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = adherenceColor(m.stats.percent),
                                )
                            }
                        }
                    }
                }

                DocSection("3. Efectos secundarios (${report.effects.size})") {
                    if (report.effects.isEmpty()) {
                        Text("No se registraron síntomas en el periodo.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Severity.entries.forEach { s ->
                                val colors = severityColors(s)
                                Surface(color = colors.container, contentColor = colors.content, shape = RoundedCornerShape(50)) {
                                    Text(
                                        "${report.severityCounts[s]} ${s.label.lowercase()}",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        report.effects.take(12).forEach { e ->
                            val at = e.occurredAt.atZone(zone)
                            Text(
                                "${Dates.dayMonth(at.toLocalDate())} ${Dates.time(at.toLocalTime())} — ${e.symptom} (${e.severity.label})" +
                                    (e.medicationName?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (report.effects.size > 12) {
                            Text(
                                "…y ${report.effects.size - 12} más en el texto compartido.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (report.stockAlerts.isNotEmpty()) {
                    DocSection("4. Observaciones") {
                        report.stockAlerts.forEach { (med, status) ->
                            Text(
                                "${med.displayName()}: " + if (status.level == StockLevel.OUT) "sin stock en casa" else "stock para ${status.daysLeft} día(s)",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant)
                Text(
                    "Información registrada por el paciente en FarmaTrack. No reemplaza la evaluación clínica.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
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
private fun WeeklyBars(report: ClinicalReport) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Row(
        Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        report.weekly.forEach { week ->
            val pct = week.stats.percent
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(pct?.let { "$it%" } ?: "—", style = MaterialTheme.typography.labelSmall, color = adherenceColor(pct))
                Box(
                    Modifier.weight(1f).fillMaxWidth(0.7f).clip(RoundedCornerShape(6.dp)).background(track),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val fraction = (pct ?: 0) / 100f
                    if (fraction > 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction)
                                .clip(RoundedCornerShape(6.dp))
                                .background(adherenceColor(pct)),
                        )
                    }
                }
                Text(
                    Dates.dayMonth(week.from),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}
