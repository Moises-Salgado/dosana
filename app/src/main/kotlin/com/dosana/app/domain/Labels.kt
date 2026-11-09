package com.dosana.app.domain

import com.dosana.app.data.db.MeasureContext
import com.dosana.app.data.db.MeasurementType
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.PillIcon
import com.dosana.app.data.db.ScheduleType
import com.dosana.app.data.db.Severity
import java.util.Locale

/**
 * Idiomas de la app. La UI usa recursos de Android; los textos que arma el dominio
 * (unidades, etiquetas de enums, reporte) salen de estas tablas para seguir siendo puro Kotlin.
 */
enum class Lang {
    ES,
    EN,
    PT,
    ;

    companion object {
        /** Español y portugués según el idioma del teléfono; cualquier otro idioma usa inglés. */
        fun current(locale: Locale = Locale.getDefault()): Lang =
            when (locale.language) {
                "es" -> ES
                "pt" -> PT
                else -> EN
            }
    }
}

/** Elige el texto del idioma indicado. */
internal fun tr(lang: Lang, es: String, en: String, pt: String): String =
    when (lang) {
        Lang.ES -> es
        Lang.EN -> en
        Lang.PT -> pt
    }

private data class FormWords(val label: String, val one: String, val many: String)

private fun MedForm.words(lang: Lang): FormWords =
    when (this) {
        MedForm.TABLET -> pick(lang, FormWords("Comprimido", "comprimido", "comprimidos"), FormWords("Tablet", "tablet", "tablets"), FormWords("Comprimido", "comprimido", "comprimidos"))
        MedForm.CAPSULE -> pick(lang, FormWords("Cápsula", "cápsula", "cápsulas"), FormWords("Capsule", "capsule", "capsules"), FormWords("Cápsula", "cápsula", "cápsulas"))
        MedForm.DROPS -> pick(lang, FormWords("Gotas", "gota", "gotas"), FormWords("Drops", "drop", "drops"), FormWords("Gotas", "gota", "gotas"))
        MedForm.SYRUP -> pick(lang, FormWords("Jarabe", "ml", "ml"), FormWords("Syrup", "ml", "ml"), FormWords("Xarope", "ml", "ml"))
        MedForm.SACHET -> pick(lang, FormWords("Sobre", "sobre", "sobres"), FormWords("Sachet", "sachet", "sachets"), FormWords("Sachê", "sachê", "sachês"))
        MedForm.INHALER -> pick(lang, FormWords("Inhalador", "puff", "puffs"), FormWords("Inhaler", "puff", "puffs"), FormWords("Inalador", "jato", "jatos"))
        MedForm.INJECTION -> pick(lang, FormWords("Inyección", "dosis", "dosis"), FormWords("Injection", "dose", "doses"), FormWords("Injeção", "dose", "doses"))
        MedForm.CREAM -> pick(lang, FormWords("Crema / gel", "aplicación", "aplicaciones"), FormWords("Cream / gel", "application", "applications"), FormWords("Creme / gel", "aplicação", "aplicações"))
        MedForm.OTHER -> pick(lang, FormWords("Otro", "unidad", "unidades"), FormWords("Other", "unit", "units"), FormWords("Outro", "unidade", "unidades"))
    }

private fun <T> pick(lang: Lang, es: T, en: T, pt: T): T =
    when (lang) {
        Lang.ES -> es
        Lang.EN -> en
        Lang.PT -> pt
    }

fun MedForm.label(lang: Lang = Lang.current()): String = words(lang).label

fun MedForm.unitSingular(lang: Lang = Lang.current()): String = words(lang).one

fun MedForm.unitPlural(lang: Lang = Lang.current()): String = words(lang).many

fun Severity.label(lang: Lang = Lang.current()): String =
    when (this) {
        Severity.MILD -> tr(lang, "Leve", "Mild", "Leve")
        Severity.MODERATE -> tr(lang, "Moderado", "Moderate", "Moderado")
        Severity.SEVERE -> tr(lang, "Severo", "Severe", "Grave")
    }

fun Severity.description(lang: Lang = Lang.current()): String =
    when (this) {
        Severity.MILD -> tr(lang, "Molesta, pero no interfiere con tu día", "Bothersome, but doesn't get in the way of your day", "Incomoda, mas não atrapalha o seu dia")
        Severity.MODERATE -> tr(lang, "Interfiere con algunas actividades", "Interferes with some activities", "Atrapalha algumas atividades")
        Severity.SEVERE -> tr(lang, "Te impide hacer tu rutina o te preocupa", "Stops your routine or worries you", "Impede a sua rotina ou preocupa você")
    }

fun PillIcon.label(lang: Lang = Lang.current()): String =
    when (this) {
        PillIcon.AUTO -> tr(lang, "Automático", "Automatic", "Automático")
        PillIcon.TABLET_ROUND -> tr(lang, "Redonda", "Round", "Redondo")
        PillIcon.TABLET_SCORED -> tr(lang, "Ranurada", "Scored", "Sulcado")
        PillIcon.TABLET_OVAL -> tr(lang, "Ovalada", "Oval", "Oval")
        PillIcon.CAPLET -> tr(lang, "Alargada", "Caplet", "Alongado")
        PillIcon.CAPSULE -> tr(lang, "Cápsula", "Capsule", "Cápsula")
        PillIcon.SOFTGEL -> tr(lang, "Perla", "Softgel", "Gelatinosa")
        PillIcon.DROPS -> tr(lang, "Gotas", "Drops", "Gotas")
        PillIcon.SYRUP -> tr(lang, "Jarabe", "Syrup", "Xarope")
        PillIcon.INHALER -> tr(lang, "Inhalador", "Inhaler", "Inalador")
        PillIcon.INJECTION -> tr(lang, "Inyección", "Injection", "Injeção")
        PillIcon.CREAM -> tr(lang, "Crema", "Cream", "Creme")
        PillIcon.SACHET -> tr(lang, "Sobre", "Sachet", "Sachê")
        PillIcon.PATCH -> tr(lang, "Parche", "Patch", "Adesivo")
        PillIcon.HEART -> tr(lang, "Corazón", "Heart", "Coração")
        PillIcon.BRAIN -> tr(lang, "Mente", "Mind", "Mente")
        PillIcon.SLEEP -> tr(lang, "Sueño", "Sleep", "Sono")
        PillIcon.VITAMIN -> tr(lang, "Vitamina", "Vitamin", "Vitamina")
        PillIcon.BLOOD -> tr(lang, "Sangre", "Blood", "Sangue")
        PillIcon.EYE -> tr(lang, "Ojos", "Eyes", "Olhos")
    }

fun ScheduleType.label(lang: Lang = Lang.current()): String =
    when (this) {
        ScheduleType.DAILY -> tr(lang, "Días de la semana", "Days of the week", "Dias da semana")
        ScheduleType.EVERY_N_DAYS -> tr(lang, "Cada ciertos días", "Every few days", "A cada alguns dias")
        ScheduleType.CYCLE -> tr(lang, "Ciclo con descanso", "Cycle with break", "Ciclo com pausa")
        ScheduleType.AS_NEEDED -> tr(lang, "Según necesidad (SOS)", "As needed (PRN)", "Se necessário (SOS)")
    }

fun DayPeriod.label(lang: Lang = Lang.current()): String =
    when (this) {
        DayPeriod.MORNING -> tr(lang, "Mañana", "Morning", "Manhã")
        DayPeriod.AFTERNOON -> tr(lang, "Tarde", "Afternoon", "Tarde")
        DayPeriod.NIGHT -> tr(lang, "Noche", "Night", "Noite")
    }

fun MeasurementType.label(lang: Lang = Lang.current()): String =
    when (this) {
        MeasurementType.BLOOD_PRESSURE -> tr(lang, "Presión arterial", "Blood pressure", "Pressão arterial")
        MeasurementType.GLUCOSE -> tr(lang, "Glucosa", "Blood glucose", "Glicemia")
        MeasurementType.WEIGHT -> tr(lang, "Peso", "Weight", "Peso")
        MeasurementType.HEART_RATE -> tr(lang, "Pulso", "Heart rate", "Frequência cardíaca")
        MeasurementType.TEMPERATURE -> tr(lang, "Temperatura", "Temperature", "Temperatura")
        MeasurementType.OXYGEN -> tr(lang, "Saturación de oxígeno", "Oxygen saturation", "Saturação de oxigênio")
    }

fun MeasureContext.label(lang: Lang = Lang.current()): String =
    when (this) {
        MeasureContext.NONE -> tr(lang, "Sin contexto", "No context", "Sem contexto")
        MeasureContext.FASTING -> tr(lang, "En ayunas", "Fasting", "Em jejum")
        MeasureContext.AFTER_MEAL -> tr(lang, "Después de comer", "After a meal", "Após refeição")
        MeasureContext.BEFORE_SLEEP -> tr(lang, "Antes de dormir", "Before bed", "Antes de dormir")
        MeasureContext.RESTING -> tr(lang, "En reposo", "At rest", "Em repouso")
        MeasureContext.AFTER_EXERCISE -> tr(lang, "Después de ejercicio", "After exercise", "Após exercício")
    }

/** Palabras sueltas que usan los formateadores del dominio. */
internal object Words {
    fun and(lang: Lang) = tr(lang, " y ", " and ", " e ")

    fun noSchedule(lang: Lang) = tr(lang, "sin horario", "no schedule", "sem horário")

    fun asNeeded(lang: Lang) = tr(lang, "según necesidad", "as needed", "se necessário")

    fun everyDay(lang: Lang) = tr(lang, "todos los días", "every day", "todos os dias")

    fun everyNDays(lang: Lang, n: Int) = tr(lang, "cada $n días", "every $n days", "a cada $n dias")

    fun cycle(lang: Lang, on: Int, off: Int) =
        tr(lang, "$on días de toma, $off de descanso", "$on days on, $off days off", "$on dias de uso, $off de pausa")

    fun day(lang: Lang, n: Int) = if (n == 1) tr(lang, "1 día", "1 day", "1 dia") else tr(lang, "$n días", "$n days", "$n dias")

    /** Abreviaturas lunes…domingo. */
    fun weekdays(lang: Lang): List<String> =
        when (lang) {
            Lang.ES -> listOf("lu", "ma", "mi", "ju", "vi", "sá", "do")
            Lang.EN -> listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
            Lang.PT -> listOf("seg", "ter", "qua", "qui", "sex", "sáb", "dom")
        }
}
