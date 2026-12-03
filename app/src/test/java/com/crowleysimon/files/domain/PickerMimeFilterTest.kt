package com.crowleysimon.files.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerMimeFilterTest {
    @Test
    fun anyTypeWins() {
        assertTrue(PickerMimeFilter.matches("application/pdf", emptyList()))
        assertTrue(PickerMimeFilter.matches("application/pdf", listOf("*/*")))
    }

    @Test
    fun wildcardsMatchTheirFamily() {
        assertTrue(PickerMimeFilter.matches("image/png", listOf("image/*")))
        assertFalse(PickerMimeFilter.matches("application/pdf", listOf("image/*")))
        assertFalse(PickerMimeFilter.matches("video/mp4", listOf("image/*", "audio/*")))
    }

    @Test
    fun exactAndParametersAreHandled() {
        assertTrue(PickerMimeFilter.matches("image/jpeg; charset=binary", listOf("image/jpeg")))
        assertTrue(PickerMimeFilter.matches("IMAGE/PNG", listOf("image/png")))
        assertFalse(PickerMimeFilter.matches("image/png", listOf("image/jpeg")))
    }

    @Test
    fun unknownFilesOnlyMatchTheGenericRequest() {
        assertFalse(PickerMimeFilter.matches(null, listOf("image/*")))
        assertTrue(PickerMimeFilter.matches("application/octet-stream", listOf("*/*")))
        assertTrue(PickerMimeFilter.matches("application/octet-stream", listOf("application/octet-stream")))
    }
}
