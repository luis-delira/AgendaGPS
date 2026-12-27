package com.luisdevlandez.agendagps.util

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Fechas y precios siempre en español de México, como en iOS. */
object Formats {
    val locale: Locale = Locale.forLanguageTag("es-MX")

    private fun Long.format(pattern: String): String =
        DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()))

    fun time(millis: Long) = millis.format("h:mm a")
    /** "10:00 a.m. – 12:00 p.m.", o solo el inicio si no tiene hora de término */
    fun timeRange(start: Long, end: Long?) = listOfNotNull(start, end).joinToString(" – ") { time(it) }
    fun date(millis: Long) = millis.format("d MMM yyyy")
    fun longDate(millis: Long) = millis.format("d 'de' MMMM 'de' yyyy")
    fun dateTime(millis: Long) = millis.format("d MMM yyyy, h:mm a")
    fun fullDateTime(millis: Long) = millis.format("EEEE d 'de' MMMM, h:mm a")
    fun monthName(month: Int): String = java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL, locale)
    fun shortDateTime(millis: Long) = millis.format("d MMM, h:mm a")
    fun month(month: YearMonth): String = DateTimeFormatter.ofPattern("MMM yy", locale).format(month)
    fun monthTitle(month: YearMonth): String =
        DateTimeFormatter.ofPattern("MMMM yyyy", locale).format(month).replaceFirstChar { it.titlecase(locale) }

    /** Punto final solo si la hora no termina ya en uno ("11:30 p.m.") */
    fun sentence(text: String) = if (text.endsWith('.')) text else "$text."

    fun price(value: Double): String = "$" + String.format(Locale.US, "%.2f", value)
    fun decimal(value: Double): String = String.format(Locale.US, "%.1f", value)
}

/** Precio escrito a mano: "1500", "1,500", "1,500.50" o "80,5". Null si no es válido. */
fun String.toPriceOrNull(): Double? {
    val text = trim().removePrefix("$").trim()
    val isThousands = '.' in text || Regex("\\d{1,3}(,\\d{3})+").matches(text)
    val normalized = if (isThousands) text.replace(",", "") else text.replace(',', '.')
    return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
}
