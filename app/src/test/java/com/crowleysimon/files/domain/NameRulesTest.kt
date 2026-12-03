package com.crowleysimon.files.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NameRulesTest {
    @Test
    fun ordinaryNamesPass() {
        assertNull(NameRules.validate("holiday photo.jpg"))
        assertNull(NameRules.validate("2026-10-19"))
        assertNull(NameRules.validate("résumé.pdf"))
    }

    @Test
    fun emptyAndSeparatorsFail() {
        assertEquals(NameError.Empty, NameRules.validate(""))
        assertEquals(NameError.Empty, NameRules.validate("   "))
        assertEquals(NameError.PathSeparator, NameRules.validate("a/b"))
        assertEquals(NameError.PathSeparator, NameRules.validate("a\\b"))
        assertEquals(NameError.PathSeparator, NameRules.validate("a\u0000b"))
    }

    @Test
    fun reservedNamesAndLengthFail() {
        assertEquals(NameError.Reserved, NameRules.validate("."))
        assertEquals(NameError.Reserved, NameRules.validate(".."))
        assertEquals(NameError.TooLong, NameRules.validate("x".repeat(256)))
    }

    @Test
    fun unchangedIsReportedWhenRenaming() {
        assertEquals(NameError.Unchanged, NameRules.validate("same.txt", originalName = "same.txt"))
        assertNull(NameRules.validate("different.txt", originalName = "same.txt"))
    }
}
