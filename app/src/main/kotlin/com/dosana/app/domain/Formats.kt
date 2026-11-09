package com.dosana.app.domain

import com.dosana.app.data.db.Days
import com.dosana.app.data.db.MedForm
import com.dosana.app.data.db.Medication
import com.dosana.app.data.db.ScheduleType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor

object Quantities {
    private val fractions = mapOf(0.25 to "¼", 0.5 to "½", 0.75 to "¾")

    /** 0.5 → "½", 1.5 → "1½", 2 → "2", 2.3 → "2,3" (o "2.3" en inglés). */
    fun format(value: Double, lang: Lang = Lang.current()): String {
        val whole = floor(value + 1e-9)
        val rest = value - whole
        if (abs(rest) < 1e-6) return whole.toLong().toString()
        fractions.entries.firstOrNull { abs(it.key - rest) < 1e-6 }?.let { (_, symbol) ->
            return if (whole == 0.0) symbol else "${whole.toLong()}$symbol"
        }
        val decimal = BigDecimal(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        return if (lang == Lang.EN) decimal else decimal.replace('.', ',')
    }

    /** "1 comprimido", "½ comprimido", "2 comprimidos". */
    fun withUnit(value: Double, form: MedForm, lang: Lang = Lang.current()): String {
        // Singular solo para cantidades entre 0 y 1 ("½ comprimido"); "0 comprimidos" va en plural.
        val unit = if (value > 1e-9 && value <= 1.0 + 1e-9) form.unitSingular(lang) else form.unitPlural(lang)
        return "${format(value, lang)} $unit"
    }

    /** Interpreta "1,5", "1.5", "½" o "1/2". */
    fun parse(text: String): Double? {
        val clean = text.trim().replace(" ", "")
        if (clean.isEmpty()) return null
        fractions.entries.forEach { (number, symbol) ->
            if (clean == symbol) return number
            if (clean.endsWith(symbol)) {
                return clean.removeSuffix(symbol).toDoubleOrNull()?.plus(number)
            }
        }
        if ('/' in clean) {
            val (a, b) = clean.split('/', limit = 2)
            val num = a.toDoubleOrNull() ?: return null
            val den = b.toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null
            return num / den
        }
        return clean.replace(',', '.').toDoubleOrNull()
    }
}

/**
 * Formato y lectura de montos. Los montos se guardan SIEMPRE en centésimas de la unidad
 * (3.990 pesos = 399000; 12,50 dólares = 1250), sin importar la moneda: así cambiar de
 * moneda en Ajustes solo cambia la etiqueta y nunca reinterpreta los números guardados.
 */
class MoneyFormat(currencyCode: String) {
    val currency: Currency = runCatching { Currency.getInstance(currencyCode) }.getOrElse { Currency.getInstance("USD") }
    val fractionDigits: Int = currency.defaultFractionDigits.coerceIn(0, 2)
    private val locale: Locale = localeFor(currency.currencyCode)

    fun format(hundredths: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        formatter.currency = currency
        formatter.minimumFractionDigits = fractionDigits
        formatter.maximumFractionDigits = fractionDigits
        val amount = BigDecimal.valueOf(hundredths).movePointLeft(2).setScale(fractionDigits, RoundingMode.HALF_UP)
        return formatter.format(amount).replace(' ', ' ')
    }

    /** Símbolo para el prefijo de los campos de precio ("$", "€", "R$"). */
    val symbol: String get() = currency.getSymbol(locale)

    /** Valor para mostrar en un campo de texto editable (sin símbolo). */
    fun toInput(hundredths: Long?): String {
        if (hundredths == null) return ""
        val amount = BigDecimal.valueOf(hundredths).movePointLeft(2).setScale(fractionDigits, RoundingMode.HALF_UP)
        val plain = if (fractionDigits == 0) amount.toPlainString() else amount.stripTrailingZeros().toPlainString()
        return plain.replace('.', ',')
    }

    /**
     * Lee lo que escribió el usuario: "24.990", "24990", "12,50" o "12.5".
     * Devuelve centésimas de la unidad monetaria.
     */
    fun parse(text: String): Long? {
        val clean = text.filter { it.isDigit() || it == ',' || it == '.' }
        if (clean.isEmpty() || clean.none { it.isDigit() }) return null
        if (fractionDigits == 0) {
            // Monedas sin decimales (CLP, PYG, JPY): el punto separa miles, "24.990" = 24990.
            val digits = clean.substringBefore(',').filter { it.isDigit() }
            return digits.toLongOrNull()?.times(100)
        }
        val lastSep = clean.indexOfLast { it == ',' || it == '.' }
        val (intPart, decPart) =
            if (lastSep >= 0 && clean.length - lastSep - 1 in 1..fractionDigits) {
                clean.substring(0, lastSep) to clean.substring(lastSep + 1)
            } else {
                clean to ""
            }
        val integer = intPart.filter { it.isDigit() }.ifEmpty { "0" }
        val decimals = decPart.padEnd(2, '0')
        return (integer + decimals).toLongOrNull()
    }

    companion object {
        val SUPPORTED =
            listOf("USD", "EUR", "GBP", "BRL", "MXN", "ARS", "CLP", "COP", "PEN", "UYU", "BOB", "PYG", "CAD", "AUD", "JPY")

        fun localeFor(code: String): Locale =
            when (code) {
                "CLP" -> Locale.forLanguageTag("es-CL")
                "ARS" -> Locale.forLanguageTag("es-AR")
                "MXN" -> Locale.forLanguageTag("es-MX")
                "COP" -> Locale.forLanguageTag("es-CO")
                "PEN" -> Locale.forLanguageTag("es-PE")
                "UYU" -> Locale.forLanguageTag("es-UY")
                "BOB" -> Locale.forLanguageTag("es-BO")
                "PYG" -> Locale.forLanguageTag("es-PY")
                "EUR" -> Locale.forLanguageTag("es-ES")
                "BRL" -> Locale.forLanguageTag("pt-BR")
                "GBP" -> Locale.UK
                "CAD" -> Locale.CANADA
                "AUD" -> Locale.forLanguageTag("en-AU")
                "JPY" -> Locale.JAPAN
                else -> Locale.US
            }

        fun defaultCurrencyCode(locale: Locale = Locale.getDefault()): String {
            val code = runCatching { Currency.getInstance(locale).currencyCode }.getOrNull()
            return if (code != null && code in SUPPORTED) code else "USD"
        }
    }
}

/** Fechas y horas en el idioma y la convención del teléfono. */
object Dates {
    private val cache = ConcurrentHashMap<Pair<String, Locale>, DateTimeFormatter>()

    private fun fmt(pattern: String, locale: Locale = Locale.getDefault()): DateTimeFormatter =
        cache.getOrPut(pattern to locale) { DateTimeFormatter.ofPattern(pattern, locale) }

    /** Estados Unidos usa mes antes que día y reloj de 12 horas. */
    private val usStyle: Boolean get() = Locale.getDefault().country == "US"

    private fun clean(text: String) = text.replace(".", "")

    private fun capitalized(text: String) = text.replaceFirstChar { it.titlecase(Locale.getDefault()) }

    fun time(value: LocalTime): String = value.format(fmt(if (usStyle) "h:mm a" else "HH:mm"))

    /** "9 nov" / "Nov 9" */
    fun short(value: LocalDate): String = clean(value.format(fmt(if (Lang.current() == Lang.EN) "MMM d" else "d MMM")))

    /** "09/11" / "11/09" */
    fun dayMonth(value: LocalDate): String = value.format(fmt(if (usStyle) "MM/dd" else "dd/MM"))

    /** "09/11/2026" / "11/09/2026" */
    fun full(value: LocalDate): String = value.format(fmt(if (usStyle) "MM/dd/yyyy" else "dd/MM/yyyy"))

    /** "Lunes 9 de noviembre" / "Monday, November 9" / "Segunda-feira, 9 de novembro" */
    fun long(value: LocalDate): String {
        val pattern =
            when (Lang.current()) {
                Lang.ES -> "EEEE d 'de' MMMM"
                Lang.PT -> "EEEE, d 'de' MMMM"
                Lang.EN -> "EEEE, MMMM d"
            }
        return capitalized(value.format(fmt(pattern)))
    }

    /** "9 de noviembre de 2026" / "November 9, 2026" */
    fun longWithYear(value: LocalDate): String =
        value.format(fmt(if (Lang.current() == Lang.EN) "MMMM d, yyyy" else "d 'de' MMMM 'de' yyyy"))

    /** "9 nov 2026" / "Nov 9, 2026" */
    fun shortWithYear(value: LocalDate): String =
        clean(value.format(fmt(if (Lang.current() == Lang.EN) "MMM d, yyyy" else "d MMM yyyy")))

    /** "nov" / "Nov" */
    fun monthShort(value: LocalDate): String = clean(value.format(fmt("MMM")))

    /** "noviembre 2026" / "November 2026" */
    fun monthYear(value: LocalDate): String = capitalizedIfEnglish(value.format(fmt("MMMM yyyy")))

    private fun capitalizedIfEnglish(text: String) = if (Lang.current() == Lang.EN) capitalized(text) else text

    /** Inicial del día de la semana para calendarios ("L", "M"… / "M", "T"…). */
    fun weekdayInitial(day: DayOfWeek): String = Words.weekdays(Lang.current())[day.value - 1].take(1).uppercase()

    fun weekdayShort(day: DayOfWeek): String = Words.weekdays(Lang.current())[day.value - 1]

    /** "13 oct – 9 nov 2026", o "1 – 30 nov 2026" dentro del mismo mes. */
    fun range(from: LocalDate, to: LocalDate): String =
        when {
            from == to -> shortWithYear(to)
            from.year != to.year -> "${shortWithYear(from)} – ${shortWithYear(to)}"
            from.month == to.month && Lang.current() != Lang.EN -> "${from.dayOfMonth} – ${shortWithYear(to)}"
            Lang.current() == Lang.EN -> "${short(from)} – ${short(to)}, ${to.year}"
            else -> "${short(from)} – ${shortWithYear(to)}"
        }

    /** "1 día", "28 días" */
    fun dayCount(days: Int): String = Words.day(Lang.current(), days)

    fun relativeDay(value: LocalDate, today: LocalDate): String {
        val lang = Lang.current()
        return when (value) {
            today -> tr(lang, "Hoy", "Today", "Hoje")
            today.minusDays(1) -> tr(lang, "Ayer", "Yesterday", "Ontem")
            today.plusDays(1) -> tr(lang, "Mañana", "Tomorrow", "Amanhã")
            else -> long(value)
        }
    }
}

/** Dosis del horario indicado considerando la dosis por horario (sin escalonamiento). */
fun Medication.amountAt(time: LocalTime): Double = timeDoses[time] ?: doseAmount

/** "1 comprimido · 08:00 y 20:00 (2)" o "1 comprimido · según necesidad". */
fun Medication.scheduleSummary(lang: Lang = Lang.current()): String {
    val dose = Quantities.withUnit(doseAmount, form, lang)
    if (scheduleType == ScheduleType.AS_NEEDED) return "$dose · ${Words.asNeeded(lang)}"
    if (times.isEmpty()) return "$dose · ${Words.noSchedule(lang)}"
    val hours =
        times.sorted().map { time ->
            val amount = amountAt(time)
            if (abs(amount - doseAmount) > 1e-9) "${Dates.time(time)} (${Quantities.format(amount, lang)})" else Dates.time(time)
        }
    val joined = if (hours.size == 1) hours.first() else hours.dropLast(1).joinToString(", ") + Words.and(lang) + hours.last()
    return "$dose · $joined"
}

/** "todos los días", "lu, mi, vi", "cada 7 días", "21 días de toma, 7 de descanso". */
fun Medication.frequencyText(lang: Lang = Lang.current()): String =
    when (scheduleType) {
        ScheduleType.DAILY ->
            if (daysMask == Days.ALL) {
                Words.everyDay(lang)
            } else {
                val names = Words.weekdays(lang)
                DayOfWeek.entries.filter { Days.contains(daysMask, it) }.joinToString(", ") { names[it.value - 1] }
            }
        ScheduleType.EVERY_N_DAYS -> Words.everyNDays(lang, intervalDays)
        ScheduleType.CYCLE -> Words.cycle(lang, cycleOnDays, cycleOffDays)
        ScheduleType.AS_NEEDED -> Words.asNeeded(lang)
    }

fun Medication.displayName(): String = if (strength.isBlank()) name else "$name $strength"
