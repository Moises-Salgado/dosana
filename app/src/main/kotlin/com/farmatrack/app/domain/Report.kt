package com.farmatrack.app.domain

import com.farmatrack.app.data.db.Days
import com.farmatrack.app.data.db.DoseLog
import com.farmatrack.app.data.db.Medication
import com.farmatrack.app.data.db.Severity
import com.farmatrack.app.data.db.SideEffect
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class PatientProfile(
    val name: String = "",
    val birthDate: LocalDate? = null,
    val conditions: String = "",
    val allergies: String = "",
    val doctorName: String = "",
    val doctorEmail: String = "",
    val doctorPhone: String = "",
) {
    fun age(today: LocalDate): Int? = birthDate?.let { Period.between(it, today).years }

    val isEmpty: Boolean get() = name.isBlank() && birthDate == null && conditions.isBlank() && allergies.isBlank()
}

data class MedicationAdherence(val medication: Medication, val stats: AdherenceStats)

data class ClinicalReport(
    val generatedAt: LocalDateTime,
    val from: LocalDate,
    val to: LocalDate,
    val weeks: Int,
    val profile: PatientProfile,
    val medications: List<Medication>,
    val overall: AdherenceStats,
    val weekly: List<PeriodAdherence>,
    val perMedication: List<MedicationAdherence>,
    val effects: List<SideEffect>,
    val stockAlerts: List<Pair<Medication, StockStatus>>,
) {
    val severityCounts: Map<Severity, Int> get() = Severity.entries.associateWith { s -> effects.count { it.severity == s } }
}

object ReportBuilder {
    private val dateTime = DateTimeFormatter.ofPattern("dd/MM HH:mm", SPANISH)
    private val dayNames =
        mapOf(
            DayOfWeek.MONDAY to "lu",
            DayOfWeek.TUESDAY to "ma",
            DayOfWeek.WEDNESDAY to "mi",
            DayOfWeek.THURSDAY to "ju",
            DayOfWeek.FRIDAY to "vi",
            DayOfWeek.SATURDAY to "sá",
            DayOfWeek.SUNDAY to "do",
        )

    fun build(
        medications: List<Medication>,
        logs: List<DoseLog>,
        effects: List<SideEffect>,
        profile: PatientProfile,
        weeks: Int,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): ClinicalReport {
        val today = now.toLocalDate()
        val from = today.minusDays(weeks * 7L - 1)
        val active = medications.filter { it.active }
        val fromInstant = from.atStartOfDay(zone).toInstant()
        return ClinicalReport(
            generatedAt = now,
            from = from,
            to = today,
            weeks = weeks,
            profile = profile,
            medications = active,
            overall = Adherence.forRange(medications, logs, from, today, now, zone),
            weekly = Adherence.byWeek(medications, logs, weeks, today, now, zone),
            perMedication =
                active.map { med ->
                    MedicationAdherence(med, Adherence.forRange(medications, logs, from, today, now, zone, med.id))
                },
            effects = effects.filter { !it.occurredAt.isBefore(fromInstant) }.sortedByDescending { it.occurredAt },
            stockAlerts =
                active.map { it to StockCalculator.status(it, today) }
                    .filter { it.second.level == StockLevel.LOW || it.second.level == StockLevel.OUT },
        )
    }

    fun frequencyText(medication: Medication): String {
        val mask = medication.daysMask
        return if (mask == Days.ALL) {
            "todos los días"
        } else {
            DayOfWeek.entries.filter { Days.contains(mask, it) }.joinToString(", ") { dayNames.getValue(it) }
        }
    }

    /** Texto listo para copiar o compartir (WhatsApp interpreta los *asteriscos* como negrita). */
    fun toText(report: ClinicalReport, zone: ZoneId = ZoneId.systemDefault()): String =
        buildString {
            val today = report.generatedAt.toLocalDate()
            val p = report.profile
            appendLine("*FICHA CLÍNICA DE TRATAMIENTO*")
            appendLine("Generada con FarmaTrack el ${Dates.full(today)} a las ${Dates.time(report.generatedAt.toLocalTime())}")
            appendLine()
            val age = p.age(today)?.let { " · $it años" }.orEmpty()
            appendLine("*Paciente:* ${p.name.ifBlank { "Sin nombre registrado" }}$age")
            if (p.conditions.isNotBlank()) appendLine("*Diagnósticos / condiciones:* ${p.conditions}")
            appendLine("*Alergias:* ${p.allergies.ifBlank { "No informadas" }}")
            if (p.doctorName.isNotBlank()) appendLine("*Médico tratante:* ${p.doctorName}")
            appendLine("*Periodo analizado:* ${Dates.full(report.from)} – ${Dates.full(report.to)} (${report.weeks} semanas)")
            appendLine()

            appendLine("*1. TRATAMIENTO ACTIVO (${report.medications.size})*")
            if (report.medications.isEmpty()) appendLine("Sin medicamentos activos registrados.")
            report.medications.forEach { med ->
                val parts = mutableListOf(med.scheduleSummary(), frequencyText(med))
                if (med.instructions.isNotBlank()) parts += med.instructions
                parts += "desde ${Dates.full(med.startDate)}"
                med.endDate?.let { parts += "hasta ${Dates.full(it)}" }
                appendLine("• ${med.displayName()} — ${parts.joinToString(" · ")}")
            }
            appendLine()

            appendLine("*2. ADHERENCIA*")
            val o = report.overall
            if (o.expected == 0) {
                appendLine("Sin tomas programadas en el periodo.")
            } else {
                appendLine(
                    "Global: ${o.percent} % (${o.taken} de ${o.expected} tomas) · omitidas: ${o.skipped} · sin registro: ${o.missed}",
                )
                appendLine("Por semana:")
                report.weekly.forEach { w ->
                    val pct = w.stats.percent?.let { "$it %" } ?: "sin tomas"
                    appendLine("  ${Dates.dayMonth(w.from)}–${Dates.dayMonth(w.to)}: $pct")
                }
                appendLine("Por medicamento:")
                report.perMedication.forEach { m ->
                    val pct = m.stats.percent?.let { "$it % (${m.stats.taken}/${m.stats.expected})" } ?: "sin tomas en el periodo"
                    appendLine("  • ${m.medication.displayName()}: $pct")
                }
            }
            appendLine()

            appendLine("*3. EFECTOS SECUNDARIOS REPORTADOS (${report.effects.size})*")
            if (report.effects.isEmpty()) {
                appendLine("El paciente no registró síntomas en el periodo.")
            } else {
                val c = report.severityCounts
                appendLine(
                    "Resumen: ${c[Severity.MILD]} leve(s) · ${c[Severity.MODERATE]} moderado(s) · ${c[Severity.SEVERE]} severo(s)",
                )
                report.effects.forEach { e ->
                    val whenText = e.occurredAt.atZone(zone).toLocalDateTime().format(dateTime)
                    val med = e.medicationName?.let { " · asociado a $it" }.orEmpty()
                    val notes = e.notes.takeIf { it.isNotBlank() }?.let { ". Nota: \"$it\"" }.orEmpty()
                    appendLine("• $whenText — ${e.symptom} (${e.severity.label})$med$notes")
                }
            }

            if (report.stockAlerts.isNotEmpty()) {
                appendLine()
                appendLine("*4. OBSERVACIONES*")
                report.stockAlerts.forEach { (med, status) ->
                    val text =
                        if (status.level == StockLevel.OUT) {
                            "sin stock en casa"
                        } else {
                            "stock para ${status.daysLeft} día(s)"
                        }
                    appendLine("• ${med.displayName()}: $text")
                }
            }
            appendLine()
            append("_Información registrada por el paciente en FarmaTrack. No reemplaza la evaluación clínica._")
        }
}
