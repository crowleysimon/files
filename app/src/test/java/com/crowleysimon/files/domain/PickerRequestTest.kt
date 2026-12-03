package com.crowleysimon.files.domain

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PickerRequestTest {
    @Test
    fun ignoresNonPickerIntents() {
        assertNull(PickerRequest.fromIntent(null))
        assertNull(PickerRequest.fromIntent(Intent(Intent.ACTION_MAIN)))
    }

    @Test
    fun readsTypeAndMultipleSelection() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            .putExtra(Intent.EXTRA_TITLE, "Choose a note")

        val request = PickerRequest.fromIntent(intent)!!

        assertTrue(request.isPicker)
        assertEquals(listOf("text/plain"), request.mimeTypes)
        assertTrue(request.allowMultiple)
        assertEquals("Choose a note", request.title)
    }

    @Test
    fun explicitMimeTypesWinAndBlankEntriesAreIgnored() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
            .setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "", "application/pdf"))

        val request = PickerRequest.fromIntent(intent)!!

        assertEquals(listOf("image/*", "application/pdf"), request.mimeTypes)
        assertFalse(request.allowMultiple)
    }

    @Test
    fun fallsBackToWildcard() {
        val request = PickerRequest.fromIntent(Intent(Intent.ACTION_GET_CONTENT))!!
        assertEquals(listOf("*/*"), request.mimeTypes)
    }
}
