package com.example.data

import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object FormatUtils {
    private val isoFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private val monthKeyFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM", Locale.US)

    private val shortMonthFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMM", Locale.US)

    fun formatTzs(amount: Double, includeSign: Boolean = false): String {
        val formatter = NumberFormat.getIntegerInstance(Locale.US)
        val rounded = abs(amount).roundToLong()
        val formatted = formatter.format(rounded)
        return when {
            includeSign && amount > 0 -> "+TZS $formatted"
            amount < 0 -> "-TZS $formatted"
            else -> "TZS $formatted"
        }
    }

    fun formatTzsCompact(amount: Double): String {
        val absVal = abs(amount)
        val prefix = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000 -> "${prefix}${String.format(Locale.US, "%.1fM", absVal / 1_000_000)}"
            absVal >= 1_000 -> "${prefix}${String.format(Locale.US, "%.0fK", absVal / 1_000)}"
            else -> "${prefix}${absVal.roundToLong()}"
        }
    }

    fun todayIso(): String = isoFormat.format(Date())

    fun isValidIsoDate(value: String): Boolean {
        return Regex("""^\d{4}-\d{2}-\d{2}$""").matches(value)
    }

    fun parseIso(dateStr: String): Date? = try {
        isoFormat.parse(dateStr)
    } catch (_: Exception) {
        null
    }

    fun monthKeyFromDate(dateStr: String): String =
        if (dateStr.length >= 7) dateStr.substring(0, 7) else monthKeyFormat.format(Date())

    fun getLastNMonths(n: Int = 6): List<Pair<String, String>> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val list = mutableListOf<Pair<String, String>>()
        for (i in (n - 1) downTo 0) {
            val c = cal.clone() as Calendar
            c.add(Calendar.MONTH, -i)
            list.add(monthKeyFormat.format(c.time) to shortMonthFormat.format(c.time))
        }
        return list
    }

    fun periodBounds(
        period: PeriodFilter,
        customStart: String = "",
        customEnd: String = ""
    ): Pair<String, String> {
        val cal = Calendar.getInstance()
        val endStr = isoFormat.format(cal.time)
        return when (period) {
            PeriodFilter.TODAY -> endStr to endStr
            PeriodFilter.WEEK -> {
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                isoFormat.format(cal.time) to endStr
            }
            PeriodFilter.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                isoFormat.format(cal.time) to endStr
            }
            PeriodFilter.YEAR -> {
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                isoFormat.format(cal.time) to endStr
            }
            PeriodFilter.CUSTOM -> {
                val s = if (isValidIsoDate(customStart)) customStart else "2000-01-01"
                val e = if (isValidIsoDate(customEnd)) customEnd else endStr
                s to e
            }
        }
    }

    fun previousPeriodBounds(period: PeriodFilter): Pair<String, String> {
        val cal = Calendar.getInstance()
        return when (period) {
            PeriodFilter.TODAY -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val d = isoFormat.format(cal.time)
                d to d
            }
            PeriodFilter.WEEK -> {
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val end = isoFormat.format(cal.time)
                cal.add(Calendar.DAY_OF_YEAR, -6)
                isoFormat.format(cal.time) to end
            }
            PeriodFilter.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.DAY_OF_MONTH, -1)
                val end = isoFormat.format(cal.time)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                isoFormat.format(cal.time) to end
            }
            PeriodFilter.YEAR -> {
                cal.add(Calendar.YEAR, -1)
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val start = isoFormat.format(cal.time)
                cal.set(Calendar.MONTH, Calendar.DECEMBER)
                cal.set(Calendar.DAY_OF_MONTH, 31)
                start to isoFormat.format(cal.time)
            }
            PeriodFilter.CUSTOM -> "" to ""
        }
    }

    fun daysUntil(dateStr: String): Long? {
        val target = parseIso(dateStr) ?: return null
        val today = parseIso(todayIso()) ?: return null
        return (target.time - today.time) / (1000L * 60L * 60L * 24L)
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
