package pt.pirilampo.app.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Amounts and dates the Portuguese way: "1 234,56 €", "9 dez. 2026". */
object Money {
    val locale: Locale = Locale.forLanguageTag("pt-PT")

    fun parse(value: String?): BigDecimal = value?.trim()?.takeIf { it.isNotEmpty() }?.toBigDecimalOrNull() ?: BigDecimal.ZERO

    /** Accepts what a user types: "12,5", "1.234,56", "12.50", "1 234". Null when it isn't a number. */
    fun parseInput(text: String): BigDecimal? {
        var t = text.trim().replace(" ", "").replace(" ", "").replace("€", "")
        if (t.isEmpty()) return null
        val lastComma = t.lastIndexOf(','); val lastDot = t.lastIndexOf('.')
        t = when {
            lastComma >= 0 && lastDot >= 0 -> if (lastComma > lastDot) t.replace(".", "").replace(',', '.') else t.replace(",", "")
            lastComma >= 0 -> t.replace(',', '.')
            else -> t
        }
        return t.toBigDecimalOrNull()
    }

    /**
     * Amount typed like on an ATM: only digits count and the comma always sits before the last two.
     * "3" -> "0,03", "33" -> "0,33", "3369" -> "33,69". Empty when there are no digits (or only zeros).
     */
    fun autoComma(typed: String): String {
        val digits = typed.filter(Char::isDigit).trimStart('0').take(11)
        if (digits.isEmpty()) return ""
        val padded = digits.padStart(3, '0')
        return padded.dropLast(2) + "," + padded.takeLast(2)
    }

    private fun formatter(decimals: Int): DecimalFormat {
        val symbols = DecimalFormatSymbols(locale).apply { groupingSeparator = ' '; decimalSeparator = ',' }
        val pattern = if (decimals <= 0) "#,##0" else "#,##0." + "0".repeat(decimals)
        return DecimalFormat(pattern, symbols)
    }

    fun format(amount: BigDecimal, symbol: String = "€", decimals: Int = 2, signed: Boolean = false): String {
        val abs = formatter(decimals).format(amount.abs().setScale(decimals.coerceAtLeast(0), RoundingMode.HALF_UP))
        val sign = when {
            amount.signum() < 0 -> "−"
            signed && amount.signum() > 0 -> "+"
            else -> ""
        }
        return "$sign$abs $symbol"
    }

    fun format(amount: String?, symbol: String = "€", decimals: Int = 2, signed: Boolean = false) = format(parse(amount), symbol, decimals, signed)

    /** Plain number for the API: "12.50". */
    fun toApi(amount: BigDecimal): String = amount.setScale(2, RoundingMode.HALF_UP).toPlainString()

    /** For editing: "12,50". */
    fun toInput(amount: String?): String = parse(amount).abs().setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
}

object Dates {
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Money.locale)
    private val full = DateTimeFormatter.ofPattern("d MMM yyyy", Money.locale)
    private val long = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", Money.locale)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Money.locale)

    /** Firefly sends ISO-8601 with offset ("2026-12-01T00:33:00+00:00") or a plain date. */
    fun parse(value: String?): LocalDate? {
        if (value.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(value).toLocalDate() }.getOrNull()
            ?: runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
    }

    fun short(value: String?): String = parse(value)?.let { if (it.year == LocalDate.now().year) dayMonth.format(it) else full.format(it) } ?: ""
    fun full(date: LocalDate): String = full.format(date)
    fun long(date: LocalDate): String = long.format(date).replaceFirstChar { it.uppercase() }
    fun month(month: YearMonth): String = monthYear.format(month).replaceFirstChar { it.uppercase() }

    /** Header for a day in a list: "Hoje", "Ontem" or "Terça-feira, 8 de dezembro". */
    fun dayHeader(date: LocalDate): String {
        val today = LocalDate.now()
        return when (date) {
            today -> "Hoje"
            today.minusDays(1) -> "Ontem"
            else -> if (date.year == today.year) long(date) else full(date)
        }
    }
}
