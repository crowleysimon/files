package com.crowleysimon.files.provider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentIdsTest {
    @Test
    fun pathsRoundTripWithoutExposingSlashes() {
        val path = "/storage/emulated/0/Download/a report (final).pdf"
        val id = DocumentIds.encode(path)
        assertEquals(false, id.contains('/'))
        assertEquals(path, DocumentIds.decode(id))
    }

    @Test
    fun unicodeIsPreserved() {
        val path = "/storage/emulated/0/Documents/résumé 日本語.txt"
        assertEquals(path, DocumentIds.decode(DocumentIds.encode(path)))
    }

    @Test
    fun malformedOrRelativeIdsAreRejected() {
        assertNull(DocumentIds.decode(""))
        assertNull(DocumentIds.decode("not base64!"))
        assertNull(DocumentIds.decode(DocumentIds.encode("relative/path")))
        assertNull(DocumentIds.decode(DocumentIds.encode("/")))
        assertNull(DocumentIds.decode(DocumentIds.encode("/a\u0000b")))
    }
}
