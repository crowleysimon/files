package com.crowleysimon.files.domain

import java.text.NumberFormat
import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    private val byteUnits = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

    private fun dateTimeFormatter(): DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault())

    private fun dateFormatter(): DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

    private fun shortDateFormatter(): DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

    private fun timeFormatter(): DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    fun bytes(value: Long): String {
        val safe = value.coerceAtLeast(0)
        if (safe < 1024) return "$safe B"
        var amount = safe.toDouble()
        var unit = 0
        while (amount >= 1024 && unit < byteUnits.lastIndex) {
            amount /= 1024.0
            unit++
        }
        val number = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            maximumFractionDigits = 1
            minimumFractionDigits = 0
        }
        return "${number.format(amount)} ${byteUnits[unit]}"
    }

    fun dateTime(epochMillis: Long, clock: Clock): String =
        dateTimeFormatter().withZone(clock.zone).format(Instant.ofEpochMilli(epochMillis))

    fun date(epochMillis: Long, clock: Clock): String =
        dateFormatter().withZone(clock.zone).format(Instant.ofEpochMilli(epochMillis))

    fun recentWhen(epochMillis: Long, clock: Clock, yesterdayLabel: String): String {
        val date = Instant.ofEpochMilli(epochMillis).atZone(clock.zone).toLocalDate()
        val today = Instant.now(clock).atZone(clock.zone).toLocalDate()
        return when {
            date == today -> timeFormatter().withZone(clock.zone).format(Instant.ofEpochMilli(epochMillis))
            date == today.minusDays(1) -> yesterdayLabel
            date.year == today.year -> shortDateFormatter().format(date)
            else -> dateFormatter().format(date)
        }
    }

    /**
     * Human-readable path for list rows and headers: strips the verbose
     * `/storage/emulated/0` Android internal storage prefix while preserving
     * full canonical paths for Details and file operations.
     */
    fun displayPath(path: String?, rootLabel: String = "Internal"): String {
        if (path.isNullOrBlank()) return ""
        val trimmed = path.trimEnd('/')
        val primaryPrefix = "/storage/emulated/0"
        return when {
            trimmed == primaryPrefix -> rootLabel
            trimmed.startsWith("$primaryPrefix/") -> trimmed.removePrefix("$primaryPrefix/")
            else -> trimmed
        }
    }
}
