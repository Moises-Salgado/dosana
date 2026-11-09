package com.dosana.app.domain

import com.dosana.app.data.db.CheckIn
import com.dosana.app.data.db.DoseLog
import com.dosana.app.data.db.DoseStatus
import com.dosana.app.data.db.Measurement
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.Severity
import com.dosana.app.data.db.SideEffect
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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

/** Uso de un medicamento SOS en el periodo. */
data class AsNeededUse(
    val medication: Medication,
    val doses: Int,
    val amount: Double,
    /** Días en que se superó el máximo diario indicado. */
    val daysOverMax: Int,
)

data class ClinicalReport(
    val generatedAt: LocalDateTime,
    val from: LocalDate,
    val to: LocalDate,
    val profile: PatientProfile,
    /** Medicamentos activos: con horario y SOS. */
    val medications: List<Medication>,
    val overall: AdherenceStats,
    val trend: AdherenceTrend,
    val perMedication: List<MedicationAdherence>,
    val asNeeded: List<AsNeededUse>,
    val effects: List<SideEffect>,
    val stockAlerts: List<Pair<Medication, StockStatus>>,
    val checkIns: CheckInSummary,
    val measurements: List<Health.Summary>,
    val patterns: List<SymptomPattern>,
) {
    /** Días del periodo, contando ambos extremos. */
    val days: Int get() = ChronoUnit.DAYS.between(from, to).toInt() + 1

    val severityCounts: Map<Severity, Int> get() = Severity.entries.associateWith { s -> effects.count { it.severity == s } }
}

object ReportBuilder {
    /**
     * Ficha del periodo [from]..[to] (ambos incluidos). Un periodo que termina en el futuro se
     * recorta a hoy, y si las fechas vienen invertidas se ordenan.
     */
    fun build(
        medications: List<Medication>,
        logs: List<DoseLog>,
        effects: List<SideEffect>,
        profile: PatientProfile,
        from: LocalDate,
        to: LocalDate,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
        checkIns: List<CheckIn> = emptyList(),
        measurements: List<Measurement> = emptyList(),
    ): ClinicalReport {
        val today = now.toLocalDate()
        val end = minOf(maxOf(from, to), today)
        val start = minOf(from, to, end)
        val active = medications.filter { it.active }
        val scheduled = active.filter { !Schedule.isAsNeeded(it) }
        val startInstant = start.atStartOfDay(zone).toInstant()
        val endInstant = end.plusDays(1).atStartOfDay(zone).toInstant()
        val periodLogs = logs.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
        val periodEffects =
            effects.filter { !it.occurredAt.isBefore(startInstant) && it.occurredAt.isBefore(endInstant) }
                .sortedByDescending { it.occurredAt }
        return ClinicalReport(
            generatedAt = now,
            from = start,
            to = end,
            profile = profile,
            medications = active,
            overall = Adherence.forRange(medications, logs, start, end, now, zone),
            trend = Adherence.trend(medications, logs, start, end, now, zone),
            perMedication =
                scheduled.map { med ->
                    MedicationAdherence(med, Adherence.forRange(medications, logs, start, end, now, zone, med.id))
                },
            asNeeded =
                medications.filter { Schedule.isAsNeeded(it) }.mapNotNull { med ->
                    val taken = periodLogs.filter { it.medicationId == med.id && it.status == DoseStatus.TAKEN }
                    if (taken.isEmpty() && !med.active) return@mapNotNull null
                    val max = med.maxDailyDoses
                    AsNeededUse(
                        medication = med,
                        doses = taken.size,
                        amount = taken.sumOf { it.amount },
                        daysOverMax = if (max == null) 0 else taken.groupBy { it.date }.count { it.value.size > max },
                    )
                },
            effects = periodEffects,
            stockAlerts =
                active.map { it to StockCalculator.status(it, today, StockCalculator.observedDailyUse(it, logs, today)) }
                    .filter { it.second.level == StockLevel.LOW || it.second.level == StockLevel.OUT },
            checkIns = Patterns.summarizeCheckIns(checkIns.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }),
            measurements = Health.summarize(measurements.filter { !it.takenAt.isBefore(startInstant) && it.takenAt.isBefore(endInstant) }),
            patterns = Patterns.symptomAfterDose(periodEffects, periodLogs, active),
        )
    }

    /** Texto listo para copiar o compartir (WhatsApp interpreta los *asteriscos* como negrita). */
    fun toText(
        report: ClinicalReport,
        zone: ZoneId = ZoneId.systemDefault(),
        lang: Lang = Lang.current(),
        units: HealthUnits = HealthUnits(),
    ): String =
        buildString {
            val t = ReportTexts(lang)
            val today = report.generatedAt.toLocalDate()
            val p = report.profile
            var section = 0
            fun header(title: String) {
                section++
                appendLine()
                appendLine("*$section. $title*")
            }

            appendLine("*${t.title}*")
            appendLine(t.generated(Dates.full(today), Dates.time(report.generatedAt.toLocalTime())))
            appendLine()
            val age = p.age(today)?.let { " · ${t.years(it)}" }.orEmpty()
            appendLine("*${t.patient}:* ${p.name.ifBlank { t.noName }}$age")
            if (p.conditions.isNotBlank()) appendLine("*${t.conditions}:* ${p.conditions}")
            appendLine("*${t.allergies}:* ${p.allergies.ifBlank { t.noneReported }}")
            if (p.doctorName.isNotBlank()) appendLine("*${t.physician}:* ${p.doctorName}")
            appendLine("*${t.period}:* ${Dates.full(report.from)} – ${Dates.full(report.to)} (${Words.day(lang, report.days)})")

            header("${t.treatment} (${report.medications.size})")
            if (report.medications.isEmpty()) appendLine(t.noMedications)
            report.medications.forEach { med ->
                val parts = mutableListOf(med.scheduleSummary(lang), med.frequencyText(lang))
                if (med.instructions.isNotBlank()) parts += med.instructions
                parts += t.since(Dates.full(med.startDate))
                med.endDate?.let { parts += t.until(Dates.full(it)) }
                appendLine("• ${med.displayName()} — ${parts.joinToString(" · ")}")
                if (med.taperSteps.isNotEmpty()) {
                    val steps = med.taperSteps.joinToString("; ") { "${Dates.dayMonth(it.from)}: ${Quantities.withUnit(it.amount, med.form, lang)}" }
                    appendLine("   ${t.taper}: $steps")
                }
            }

            header(t.adherence)
            val o = report.overall
            if (o.expected == 0) {
                appendLine(t.noScheduled)
            } else {
                appendLine(t.overall(o.percent ?: 0, o.taken, o.expected, o.skipped, o.missed))
                appendLine(if (report.trend.unit == TrendUnit.WEEK) t.byWeek else t.byMonth)
                report.trend.periods.forEach { w ->
                    val pct = w.stats.percent?.let { "$it %" } ?: t.noDoses
                    val label =
                        if (report.trend.unit == TrendUnit.WEEK) {
                            "${Dates.dayMonth(w.from)}–${Dates.dayMonth(w.to)}"
                        } else {
                            Dates.monthYear(w.from)
                        }
                    appendLine("  $label: $pct")
                }
                appendLine(t.byMedication)
                report.perMedication.forEach { m ->
                    val pct = m.stats.percent?.let { "$it % (${m.stats.taken}/${m.stats.expected})" } ?: t.noDosesInPeriod
                    appendLine("  • ${m.medication.displayName()}: $pct")
                }
            }
            if (report.asNeeded.isNotEmpty()) {
                appendLine("*${t.asNeededTitle}*")
                report.asNeeded.forEach { use ->
                    val total = Quantities.withUnit(use.amount, use.medication.form, lang)
                    val over = if (use.daysOverMax > 0) " · ${t.overMax(use.daysOverMax)}" else ""
                    appendLine("  • ${use.medication.displayName()}: ${t.doses(use.doses)} ($total)$over")
                }
            }

            header("${t.effects} (${report.effects.size})")
            if (report.effects.isEmpty()) {
                appendLine(t.noEffects)
            } else {
                val c = report.severityCounts
                appendLine(t.effectSummary(c[Severity.MILD] ?: 0, c[Severity.MODERATE] ?: 0, c[Severity.SEVERE] ?: 0))
                report.effects.forEach { e ->
                    val whenText = "${Dates.dayMonth(e.occurredAt.atZone(zone).toLocalDate())} ${Dates.time(e.occurredAt.atZone(zone).toLocalTime())}"
                    val details = mutableListOf(e.severity.label(lang), "${e.effectiveIntensity}/10")
                    Patterns.duration(e)?.let { details += t.lasted(Patterns.formatDuration(it, lang)) }
                    val extra = mutableListOf<String>()
                    e.medicationName?.let { extra += t.associated(it) }
                    if (e.bodyArea.isNotBlank()) extra += "${t.area}: ${e.bodyArea}"
                    if (e.relief.isNotBlank()) extra += "${t.relief}: ${e.relief}"
                    val extraText = if (extra.isEmpty()) "" else " · " + extra.joinToString(" · ")
                    val notes = e.notes.takeIf { it.isNotBlank() }?.let { ". ${t.note}: \"$it\"" }.orEmpty()
                    appendLine("• $whenText — ${e.symptom} (${details.joinToString(", ")})$extraText$notes")
                }
                if (report.patterns.isNotEmpty()) {
                    appendLine(t.patternsTitle)
                    report.patterns.forEach { pat ->
                        appendLine("  • ${t.pattern(pat.symptom, pat.afterDose, pat.occurrences, pat.windowHours, pat.medicationNames(lang))}")
                    }
                }
            }

            if (report.measurements.isNotEmpty()) {
                header(t.measurements)
                report.measurements.forEach { s ->
                    val avg =
                        if (s.average2 != null) {
                            "${Health.formatValue(s.type, s.average, units, lang)}/${Health.formatValue(s.type, s.average2, units, lang)}"
                        } else {
                            Health.formatValue(s.type, s.average, units, lang)
                        }
                    val unit = Health.unit(s.type, units, lang)
                    val latest = Health.format(s.latest, units, lang)
                    val latestDate = Dates.dayMonth(s.latest.takenAt.atZone(zone).toLocalDate())
                    val out = if (s.outOfRange > 0) " · ${t.outOfRange(s.outOfRange)}" else ""
                    appendLine("• ${s.type.label(lang)}: ${t.readings(s.count)} · ${t.average} $avg $unit · ${t.latest} $latest ($latestDate)$out")
                }
            }

            val ci = report.checkIns
            if (ci.days > 0) {
                header(t.wellbeing)
                val parts = mutableListOf(t.daysLogged(ci.days))
                ci.mood?.let { parts += "${t.mood} ${one(it, lang)}/5" }
                ci.energy?.let { parts += "${t.energy} ${one(it, lang)}/5" }
                ci.sleep?.let { parts += "${t.sleep} ${one(it, lang)}/5" }
                ci.pain?.let { parts += "${t.pain} ${one(it, lang)}/10" }
                appendLine(parts.joinToString(" · "))
            }

            if (report.stockAlerts.isNotEmpty()) {
                header(t.notes)
                report.stockAlerts.forEach { (med, status) ->
                    val text = if (status.level == StockLevel.OUT) t.outOfStock else t.stockFor(status.daysLeft ?: 0)
                    appendLine("• ${med.displayName()}: $text")
                }
            }
            appendLine()
            append("_${t.disclaimer}_")
        }

    private fun one(value: Double, lang: Lang): String = Quantities.format(Math.round(value * 10) / 10.0, lang)
}

/** Textos del reporte en cada idioma. */
private class ReportTexts(private val lang: Lang) {
    private fun s(es: String, en: String, pt: String) = tr(lang, es, en, pt)

    val title = s("FICHA CLÍNICA DE TRATAMIENTO", "TREATMENT SUMMARY", "FICHA CLÍNICA DE TRATAMENTO")

    fun generated(date: String, time: String) =
        s("Generada con Dosana el $date a las $time", "Generated with Dosana on $date at $time", "Gerada com o Dosana em $date às $time")

    val patient = s("Paciente", "Patient", "Paciente")

    fun years(n: Int) = s("$n años", "$n years old", "$n anos")

    val noName = s("Sin nombre registrado", "No name recorded", "Sem nome registrado")
    val conditions = s("Diagnósticos / condiciones", "Conditions", "Diagnósticos / condições")
    val allergies = s("Alergias", "Allergies", "Alergias")
    val noneReported = s("No informadas", "None reported", "Não informadas")
    val physician = s("Médico tratante", "Physician", "Médico responsável")
    val period = s("Periodo analizado", "Period", "Período analisado")
    val treatment = s("TRATAMIENTO ACTIVO", "CURRENT TREATMENT", "TRATAMENTO ATUAL")
    val noMedications = s("Sin medicamentos activos registrados.", "No active medications recorded.", "Nenhum medicamento ativo registrado.")

    fun since(date: String) = s("desde $date", "since $date", "desde $date")

    fun until(date: String) = s("hasta $date", "until $date", "até $date")

    val taper = s("Dosis escalonada", "Tapering", "Dose escalonada")
    val adherence = s("ADHERENCIA", "ADHERENCE", "ADESÃO")
    val noScheduled = s("Sin tomas programadas en el periodo.", "No scheduled doses in this period.", "Nenhuma dose programada no período.")

    fun overall(pct: Int, taken: Int, expected: Int, skipped: Int, missed: Int) =
        s(
            "Global: $pct % ($taken de $expected tomas) · omitidas: $skipped · sin registro: $missed",
            "Overall: $pct % ($taken of $expected doses) · skipped: $skipped · not recorded: $missed",
            "Geral: $pct % ($taken de $expected doses) · puladas: $skipped · sem registro: $missed",
        )

    val byWeek = s("Por semana:", "By week:", "Por semana:")
    val byMonth = s("Por mes:", "By month:", "Por mês:")
    val noDoses = s("sin tomas", "no doses", "sem doses")
    val byMedication = s("Por medicamento:", "By medication:", "Por medicamento:")
    val noDosesInPeriod = s("sin tomas en el periodo", "no doses in this period", "sem doses no período")
    val asNeededTitle = s("Según necesidad (SOS):", "As needed (PRN):", "Se necessário (SOS):")

    fun doses(n: Int) = if (n == 1) s("1 toma", "1 dose", "1 dose") else s("$n tomas", "$n doses", "$n doses")

    fun overMax(days: Int) =
        if (days == 1) s("máximo diario superado 1 día", "daily maximum exceeded on 1 day", "máximo diário excedido em 1 dia")
        else s("máximo diario superado $days días", "daily maximum exceeded on $days days", "máximo diário excedido em $days dias")

    val effects = s("EFECTOS SECUNDARIOS REPORTADOS", "REPORTED SIDE EFFECTS", "EFEITOS COLATERAIS RELATADOS")
    val noEffects = s("El paciente no registró síntomas en el periodo.", "The patient recorded no symptoms in this period.", "O paciente não registrou sintomas no período.")

    fun effectSummary(mild: Int, moderate: Int, severe: Int) =
        s(
            "Resumen: $mild leve(s) · $moderate moderado(s) · $severe severo(s)",
            "Summary: $mild mild · $moderate moderate · $severe severe",
            "Resumo: $mild leve(s) · $moderate moderado(s) · $severe grave(s)",
        )

    fun lasted(duration: String) = s("duró $duration", "lasted $duration", "durou $duration")

    fun associated(med: String) = s("tras $med", "after $med", "após $med")

    val area = s("zona", "area", "região")
    val relief = s("alivio", "relief", "alívio")
    val note = s("Nota", "Note", "Nota")
    val patternsTitle = s("Patrones detectados:", "Patterns found:", "Padrões detectados:")

    fun pattern(symptom: String, hits: Int, total: Int, hours: Int, med: String) =
        s(
            "\"$symptom\" apareció $hits de $total veces dentro de $hours h tras $med",
            "\"$symptom\" appeared $hits of $total times within $hours h after $med",
            "\"$symptom\" apareceu $hits de $total vezes até $hours h após $med",
        )

    val measurements = s("MEDICIONES", "MEASUREMENTS", "MEDIÇÕES")

    fun readings(n: Int) = if (n == 1) s("1 registro", "1 reading", "1 registro") else s("$n registros", "$n readings", "$n registros")

    val average = s("promedio", "average", "média")
    val latest = s("última", "latest", "última")

    fun outOfRange(n: Int) = s("$n fuera de rango", "$n out of range", "$n fora da faixa")

    val wellbeing = s("BIENESTAR DIARIO", "DAILY WELL-BEING", "BEM-ESTAR DIÁRIO")

    fun daysLogged(n: Int) = s("$n días registrados", "$n days logged", "$n dias registrados")

    val mood = s("ánimo", "mood", "humor")
    val energy = s("energía", "energy", "energia")
    val sleep = s("sueño", "sleep", "sono")
    val pain = s("dolor", "pain", "dor")
    val notes = s("OBSERVACIONES", "NOTES", "OBSERVAÇÕES")
    val outOfStock = s("sin stock en casa", "out of stock at home", "sem estoque em casa")

    fun stockFor(days: Int) = if (days == 1) s("stock para 1 día", "stock for 1 day", "estoque para 1 dia") else s("stock para $days días", "stock for $days days", "estoque para $days dias")

    val disclaimer =
        s(
            "Información registrada por el paciente en Dosana. No reemplaza la evaluación clínica.",
            "Information recorded by the patient in Dosana. It does not replace clinical evaluation.",
            "Informações registradas pelo paciente no Dosana. Não substituem a avaliação clínica.",
        )
}
