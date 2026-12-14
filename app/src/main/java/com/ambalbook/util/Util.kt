package com.ambalbook.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

val RU: Locale = Locale.forLanguageTag("ru")

fun today(): Long = LocalDate.now().toEpochDay()
fun Long.toDate(): LocalDate = LocalDate.ofEpochDay(this)

/** Ключ для поиска «того же самого» блюда / упражнения. */
fun normalizeKey(name: String): String = name.lowercase(RU)
    .replace('ё', 'е')
    .replace(Regex("[«»\"'`“”„]"), "")
    .replace(Regex("\\s+"), " ")
    .trim()

fun String.capitalizeFirst(): String = replaceFirstChar { if (it.isLowerCase()) it.titlecase(RU) else it.toString() }

fun roman(n: Int): String {
    if (n <= 0 || n >= 4000) return n.toString()
    val values = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
    val symbols = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
    var x = n
    return buildString {
        for (i in values.indices) while (x >= values[i]) { append(symbols[i]); x -= values[i] }
    }
}

private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", RU)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", RU)
private val shortDate = DateTimeFormatter.ofPattern("dd.MM", RU)

fun LocalDate.human(): String {
    val now = LocalDate.now()
    return when (this) {
        now -> "Сегодня"
        now.minusDays(1) -> "Вчера"
        else -> if (year == now.year) format(dayMonth) else format(dayMonthYear)
    }
}

fun LocalDate.full(): String = format(dayMonthYear)
fun LocalDate.short(): String = format(shortDate)
fun LocalDate.weekday(): String = dayOfWeek.getDisplayName(TextStyle.FULL, RU).capitalizeFirst()
fun LocalDate.weekdayShort(): String = dayOfWeek.getDisplayName(TextStyle.SHORT, RU).uppercase(RU)

/** Форматирование чисел без лишних нулей: 12 → "12", 12.5 → "12.5". */
fun Double.fmt(maxDecimals: Int = 1): String {
    val factor = Math.pow(10.0, maxDecimals.toDouble())
    val r = (this * factor).roundToInt() / factor
    return if (abs(r - r.roundToInt()) < 1e-9) r.roundToInt().toString() else r.toString()
}

fun Double?.fmtOrDash(maxDecimals: Int = 1): String = this?.fmt(maxDecimals) ?: "—"

fun String.toDoubleOrNullLenient(): Double? = trim().replace(',', '.').toDoubleOrNull()
