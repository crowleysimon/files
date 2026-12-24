package com.crowleysimon.files.provider

import android.app.AppOpsManager
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.crowleysimon.files.domain.MimeTypes
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.testing.FakeStorageLocations
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowEnvironment

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentsProviderTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun exposesStorageRootsAndChildDocuments() {
        val root = temp.newFolder("storage")
        val folder = File(root, "Documents").apply { mkdir() }
        File(folder, "note.txt").writeText("hello")
        val provider = provider(root)

        provider.queryRoots(null).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.count)
            assertEquals("Internal", cursor.getString(cursor.getColumnIndexOrThrow(android.provider.DocumentsContract.Root.COLUMN_TITLE)))
        }

        provider.queryChildDocuments(DocumentIds.encode(root.path), null, null as String?).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Documents", cursor.getString(cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)))
        }
    }

    @Test
    fun bundleChildQueryKeepsDirectoriesAndFiltersFilesByMimeType() {
        val root = temp.newFolder("storage")
        val folder = File(root, "Documents").apply { mkdir() }
        File(folder, "texts").mkdir()
        File(folder, "note.txt").writeText("hello")
        File(folder, "statement.pdf").writeText("pdf")
        File(folder, "photo.png").writeBytes(byteArrayOf(0))
        File(folder, "song.mp3").writeBytes(byteArrayOf(0))
        val provider = provider(root)

        val queryArgs = Bundle().apply {
            putStringArray(DocumentsContract.QUERY_ARG_MIME_TYPES, arrayOf("text/plain"))
        }
        val names = mutableListOf<String>()
        provider.queryChildDocuments(DocumentIds.encode(folder.path), null, queryArgs).use { cursor ->
            while (cursor.moveToNext()) {
                names += cursor.getString(cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME))
            }
        }

        assertEquals(listOf("texts", "note.txt"), names)
    }

    @Test
    fun returnsNoRootsWithoutAllFilesAccess() {
        val root = temp.newFolder("storage")
        val provider = provider(root)
        setAllFilesAccess(AppOpsManager.MODE_IGNORED)

        provider.queryRoots(null).use { cursor ->
            assertEquals(0, cursor.count)
            assertFalse(cursor.moveToFirst())
        }
    }

    @Test
    fun searchFindsDescendantsAndDocumentTypeIsCorrect() {
        val root = temp.newFolder("storage")
        val folder = File(root, "Notes").apply { mkdir() }
        val note = File(folder, "note.txt").apply { writeText("hello") }
        val provider = provider(root)

        provider.querySearchDocuments(DocumentIds.encode(root.path), "note.txt", null).use { cursor ->
            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals(
                note.path,
                DocumentIds.decode(cursor.getString(cursor.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID))),
            )
        }

        assertEquals(MimeTypes.forName(note.name), provider.getDocumentType(DocumentIds.encode(note.path)))
        assertEquals(MimeTypes.DIRECTORY, provider.getDocumentType(DocumentIds.encode(folder.path)))
        assertTrue(provider.isChildDocument(DocumentIds.encode(root.path), DocumentIds.encode(note.path)))
        assertFalse(provider.isChildDocument(DocumentIds.encode(folder.path), DocumentIds.encode(root.path)))
    }

    @Test
    fun readsFilesAndRejectsWritesOutsideRoots() {
        val root = temp.newFolder("storage")
        val note = File(root, "note.txt").apply { writeText("hello") }
        val provider = provider(root)

        provider.openDocument(DocumentIds.encode(note.path), "r", null).use { descriptor ->
            val text = FileInputStream(descriptor.fileDescriptor).bufferedReader().use { it.readText() }
            assertEquals("hello", text)
        }

        assertThrows(FileNotFoundException::class.java) {
            provider.openDocument(DocumentIds.encode(note.path), "w", null)
        }
        assertThrows(FileNotFoundException::class.java) {
            provider.queryDocument(DocumentIds.encode("/etc/passwd"), null)
        }
    }

    @Test
    fun searchBoundsVisitsHonorsCancellationAndDoesNotFollowSymlinks() {
        val root = temp.newFolder("search-root")
        val provider = provider(root)
        val cancelled = android.os.CancellationSignal().apply { cancel() }
        assertThrows(com.crowleysimon.files.data.SearchCancelledException::class.java) {
            provider.querySearchDocuments(DocumentIds.encode(root.path), "none", null, cancelled)
        }
        repeat(4_001) { File(root, "item-$it").writeText("x") }
        provider.querySearchDocuments(DocumentIds.encode(root.path), "no-match", null).use { cursor ->
            assertTrue(cursor.extras.getBoolean("files:truncated"))
        }
        val outside = temp.newFolder("outside").apply { File(this, "secret").writeText("do not enumerate") }
        try {
            java.nio.file.Files.createSymbolicLink(File(root, "link").toPath(), outside.toPath())
        } catch (_: Exception) {
            org.junit.Assume.assumeNoException("Symlinks are not supported by this fixture", null)
        }
        provider.querySearchDocuments(DocumentIds.encode(root.path), "secret", null).use { cursor ->
            assertEquals(0, cursor.count)
        }
    }

    private fun provider(root: File): FilesDocumentsProvider {        setAllFilesAccess(AppOpsManager.MODE_ALLOWED)
        return FilesDocumentsProvider().apply {
            locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false)))
        }
    }

    private fun setAllFilesAccess(mode: Int) {
        val context = RuntimeEnvironment.getApplication()
        // Environment.isExternalStorageManager() reads the primary external
        // directory before consulting AppOps, and Robolectric only knows about
        // directories registered through ShadowEnvironment.
        ShadowEnvironment.addExternalDir("primary")
        shadowOf(context.getSystemService(AppOpsManager::class.java)).setMode(
            // Hidden system API constant; value matches
            // AppOpsManager.OPSTR_MANAGE_EXTERNAL_STORAGE.
            "android:manage_external_storage",
            context.applicationInfo.uid,
            context.packageName,
            mode,
        )
    }
}
