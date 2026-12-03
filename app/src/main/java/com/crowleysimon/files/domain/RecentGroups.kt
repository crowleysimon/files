package com.crowleysimon.files.domain

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object RecentGroups {
    fun byDay(files: List<RecentFile>, clock: Clock): List<RecentGroup> {
        if (files.isEmpty()) return emptyList()
        val today = LocalDate.now(clock)
        val grouped = files.groupBy { file ->
            val date = Instant.ofEpochMilli(file.sortAt).atZone(clock.zone).toLocalDate()
            when {
                !date.isBefore(today) -> RecentPeriod.TODAY
                date == today.minusDays(1) -> RecentPeriod.YESTERDAY
                ChronoUnit.DAYS.between(date, today) in 2..6 -> RecentPeriod.THIS_WEEK
                else -> RecentPeriod.EARLIER
            }
        }
        return RecentPeriod.entries.mapNotNull { period ->
            grouped[period]?.let { group ->
                val sorted = group.sortedWith(
                    compareByDescending<RecentFile> { it.sortAt }
                        .thenByDescending { it.addedAt }
                        .thenBy { it.name.lowercase() },
                )
                RecentGroup(period, sorted)
            }
        }
    }
}
