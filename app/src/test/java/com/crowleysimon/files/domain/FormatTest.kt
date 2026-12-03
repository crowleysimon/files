package com.crowleysimon.files.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    private val clock = Clock.fixed(Instant.parse("2026-10-19T14:32:00Z"), ZoneOffset.UTC)

    @Test
    fun bytesUseBinaryUnitsAndKeepOneFraction() {
        assertEquals("0 B", Format.bytes(0))
        assertEquals("512 B", Format.bytes(512))
        assertEquals("1.5 KB", Format.bytes(1536))
        assertEquals("1 MB", Format.bytes(1024L * 1024L))
        assertEquals("1.5 GB", Format.bytes(1024L * 1024L * 1536L))
    }

    @Test
    fun dateTimeIsReadableAndLocalised() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("19 Oct 2026, 14:32", Format.dateTime(clock.millis(), clock))
            assertEquals("19 Oct 2026", Format.date(clock.millis(), clock))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun recentWhenCompressesTodayAndYesterday() {
        assertEquals("14:32", Format.recentWhen(clock.millis(), clock, "Yesterday"))
        assertEquals("Yesterday", Format.recentWhen(clock.millis() - 24 * 60 * 60 * 1000, clock, "Yesterday"))
        assertEquals("16 Oct", Format.recentWhen(clock.millis() - 3 * 24 * 60 * 60 * 1000, clock, "Yesterday"))
        assertEquals("19 Oct 2025", Format.recentWhen(clock.millis() - 365L * 24 * 60 * 60 * 1000, clock, "Yesterday"))
    }
}
