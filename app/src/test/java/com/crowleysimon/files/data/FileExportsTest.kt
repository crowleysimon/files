package com.crowleysimon.files.data

import android.content.ContentResolver
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.testing.FakeStorageLocations
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FileExportsTest {
    @get:Rule val temp = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var source: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        source = temp.newFile("note.txt").apply { writeText("private export") }
    }

    private fun exports(root: File? = temp.root) = FileExports(
        context,
        StorageRootPolicy(FakeStorageLocations(root?.let {
            listOf(StorageRoot("test", "Test", it.path, false))
        }.orEmpty())),
        Dispatchers.Unconfined,
    )

    @Test
    fun exportCopiesOnlyAnApprovedRegularFileIntoCache() = runTest {
        val uri = exports().uriFor(source)

        assertEquals(ContentResolver.SCHEME_CONTENT, uri.scheme)
        assertEquals("${context.packageName}.fileprovider", uri.authority)
        assertFalse(uri.toString().contains(temp.root.path))
        assertEquals("private export", context.contentResolver.openInputStream(uri)!!.bufferedReader().readText())
        val exported = File(context.cacheDir, "exports").listFiles().orEmpty().single()
        assertTrue(exported.canonicalPath.startsWith(File(context.cacheDir, "exports").canonicalPath + File.separator))
        assertTrue(source.readText().isNotEmpty())
    }

    @Test
    fun removedRootOrNonFileCannotReceiveAGrant() = runTest {
        for (candidate in listOf(source, temp.root)) {
            try {
                exports(root = null).uriFor(candidate)
                fail("unapproved source must not be exported")
            } catch (_: java.io.IOException) {
                // A vanished volume is also forbidden.
            } catch (_: IllegalArgumentException) {
                val pending = File(context.cacheDir, "exports").listFiles().orEmpty()
                assertTrue(pending.none { it.name.endsWith(".pending") })
            }
        }
        try {
            exports().uriFor(temp.root)
            fail("directories must not be exported")
        } catch (_: IllegalArgumentException) {
            // No provider grant or raw external path is produced.
        }
    }
}
