package com.crowleysimon.files.data

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.crowleysimon.files.provider.DocumentIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PickerDeliveryTest {
    private val resolver = RuntimeEnvironment.getApplication().contentResolver
    private val uris = listOf(
        Uri.parse("content://com.example.documents/one"),
        Uri.parse("content://com.example.documents/two"),
    )

    @Test
    fun openDocumentResultCarriesEveryUriAndPersistableGrant() {
        val result = PickerDelivery.resultIntent(Intent.ACTION_OPEN_DOCUMENT, uris, resolver)

        assertEquals(uris.first(), result.data)
        assertEquals(2, result.clipData!!.itemCount)
        assertTrue(result.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertTrue(result.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION != 0)
    }

    @Test
    fun getContentDoesNotClaimPersistablePermission() {
        val result = PickerDelivery.resultIntent(Intent.ACTION_GET_CONTENT, uris, resolver)

        assertTrue(result.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(0, result.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
    }

    @Test
    fun deliveryUrisAreDocumentsProviderUrisThatDecodeToTheChosenPath() {
        val path = "/storage/emulated/0/Download/note.txt"
        val uri = PickerDelivery.uris(listOf(path), "com.example.documents").single()

        assertEquals("com.example.documents", uri.authority)
        assertEquals(path, DocumentIds.decode(DocumentsContract.getDocumentId(uri)))
    }

    @Test
    fun emptyDeliveryHasNoData() {
        val result = PickerDelivery.resultIntent(Intent.ACTION_OPEN_DOCUMENT, emptyList(), resolver)

        assertEquals(null, result.data)
        assertEquals(null, result.clipData)
    }
}
