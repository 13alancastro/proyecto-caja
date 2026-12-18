package com.example.ui.components

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object CurrencyUtils {
    private val localeEsMx = Locale("es", "MX")

    fun formatCents(cents: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(localeEsMx)
        formatter.minimumFractionDigits = 2
        formatter.maximumFractionDigits = 2
        return formatter.format(cents / 100.0)
    }

    fun parseAmountToCents(input: String): Long? {
        val cleaned = input.trim().replace(",", ".")
        if (cleaned.isEmpty()) return 0L
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value < 0.0 || value > 1_000_000_000.0) return null
        return (value * 100.0).roundToLong()
    }

    fun formatCentsForInput(cents: Long): String {
        if (cents == 0L) return ""
        val whole = cents / 100
        val rem = cents % 100
        return if (rem == 0L) whole.toString() else String.format(Locale.US, "%d.%02d", whole, rem)
    }

    fun todayDateKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun dateKeyFromMillis(millis: Long): String {
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = millis
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatDateDisplay(dateKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            val formatter = SimpleDateFormat("d 'de' MMMM, yyyy", Locale("es", "ES"))
            formatter.format(date).replaceFirstChar { it.uppercase() }
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatShortDateDisplay(dateKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            val formatter = SimpleDateFormat("dd MMM yyyy", Locale("es", "ES"))
            formatter.format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun greetingForHour(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour in 5..11 -> "Buenos días"
            hour in 12..18 -> "Buenas tardes"
            else -> "Buenas noches"
        }
    }
}
