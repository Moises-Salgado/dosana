package com.farmatrack.app.domain

import com.farmatrack.app.data.db.MedForm
import com.farmatrack.app.data.db.Medication
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

val SPANISH: Locale = Locale.forLanguageTag("es-CL")

object Quantities {
    private val fractions = mapOf(0.25 to "¼", 0.5 to "½", 0.75 to "¾")

    /** 0.5 → "½", 1.5 → "1½", 2 → "2", 2.3 → "2,3". */
    fun format(value: Double): String {
        val whole = floor(value + 1e-9)
        val rest = value - whole
        if (abs(rest) < 1e-6) return whole.toLong().toString()
        fractions.entries.firstOrNull { abs(it.key - rest) < 1e-6 }?.let { (_, symbol) ->
            return if (whole == 0.0) symbol else "${whole.toLong()}$symbol"
        }
        val decimal = BigDecimal(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        return decimal.toPlainString().replace('.', ',')
    }

    /** "1 comprimido", "½ comprimido", "2 comprimidos". */
    fun withUnit(value: Double, form: MedForm): String {
        val unit = if (value <= 1.0 + 1e-9) form.unitSingular else form.unitPlural
        return "${format(value)} $unit"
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
    val currency: Currency = runCatching { Currency.getInstance(currencyCode) }.getOrElse { Currency.getInstance("CLP") }
    val fractionDigits: Int = currency.defaultFractionDigits.coerceIn(0, 2)
    private val locale: Locale = localeFor(currency.currencyCode)

    fun format(hundredths: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        formatter.currency = currency
        formatter.minimumFractionDigits = fractionDigits
        formatter.maximumFractionDigits = fractionDigits
        val amount = BigDecimal.valueOf(hundredths).movePointLeft(2).setScale(fractionDigits, RoundingMode.HALF_UP)
        return formatter.format(amount).replace(' ', ' ')
    }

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
            // En pesos chilenos el punto separa miles: "24.990" = 24990.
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
        val SUPPORTED = listOf("CLP", "ARS", "MXN", "COP", "PEN", "UYU", "BOB", "PYG", "EUR", "USD")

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
                else -> Locale.US
            }

        fun defaultCurrencyCode(locale: Locale = Locale.getDefault()): String {
            val code = runCatching { Currency.getInstance(locale).currencyCode }.getOrNull()
            return if (code != null && code in SUPPORTED) code else "CLP"
        }
    }
}

object Dates {
    private val time = DateTimeFormatter.ofPattern("HH:mm", SPANISH)
    private val short = DateTimeFormatter.ofPattern("d MMM", SPANISH)
    private val dayMonth = DateTimeFormatter.ofPattern("dd/MM", SPANISH)
    private val full = DateTimeFormatter.ofPattern("dd/MM/yyyy", SPANISH)
    private val long = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", SPANISH)
    private val longYear = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", SPANISH)

    fun time(value: LocalTime): String = value.format(time)

    fun short(value: LocalDate): String = value.format(short).replace(".", "")

    fun dayMonth(value: LocalDate): String = value.format(dayMonth)

    fun full(value: LocalDate): String = value.format(full)

    fun long(value: LocalDate): String = value.format(long).replaceFirstChar { it.titlecase(SPANISH) }

    fun longWithYear(value: LocalDate): String = value.format(longYear)

    fun relativeDay(value: LocalDate, today: LocalDate): String =
        when (value) {
            today -> "Hoy"
            today.minusDays(1) -> "Ayer"
            else -> long(value)
        }
}

/** "1 comprimido · 08:00 y 20:00" */
fun Medication.scheduleSummary(): String {
    val dose = Quantities.withUnit(doseAmount, form)
    if (times.isEmpty()) return "$dose · sin horario"
    val hours = times.sorted().map(Dates::time)
    val joined =
        if (hours.size == 1) hours.first() else hours.dropLast(1).joinToString(", ") + " y " + hours.last()
    return "$dose · $joined"
}

fun Medication.displayName(): String = if (strength.isBlank()) name else "$name $strength"
