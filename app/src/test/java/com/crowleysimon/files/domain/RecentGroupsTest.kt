package com.crowleysimon.files.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentGroupsTest {
    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun filesAreGroupedIntoFourReadablePeriods() {
        val files = listOf(
            recent("today.txt", "2026-10-19T10:00:00Z"),
            recent("yesterday.txt", "2026-10-18T10:00:00Z"),
            recent("week.txt", "2026-10-16T10:00:00Z"),
            recent("old.txt", "2026-10-01T10:00:00Z"),
        )
        val groups = RecentGroups.byDay(files, clock)
        assertEquals(listOf(RecentPeriod.TODAY, RecentPeriod.YESTERDAY, RecentPeriod.THIS_WEEK, RecentPeriod.EARLIER), groups.map { it.period })
        assertEquals(listOf("today.txt"), groups[0].files.map { it.name })
        assertEquals(listOf("old.txt"), groups[3].files.map { it.name })
    }

    @Test
    fun emptyInputProducesNoGroups() {
        assertEquals(emptyList<RecentGroup>(), RecentGroups.byDay(emptyList(), clock))
    }

    private fun recent(name: String, instant: String) = RecentFile(
        path = "/storage/emulated/0/$name",
        name = name,
        size = 1,
        modifiedAt = Instant.parse(instant).toEpochMilli(),
        addedAt = Instant.parse(instant).toEpochMilli(),
        openedAt = 0,
        mimeType = MimeTypes.forName(name),
    )
}
