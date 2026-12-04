package com.crowleysimon.files.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.crowleysimon.files.R
import com.crowleysimon.files.domain.StorageShortcut
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StorageShortcutsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun onlyExistingTopLevelFoldersBecomeShortcuts() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val root = temp.newFolder("storage")
        File(root, "Download").mkdir()
        File(root, "Documents").mkdir()
        File(root, "Pictures").mkdir()
        File(root, "NotAFolder").writeText("x")

        val shortcuts = StorageShortcuts.existing(root.path, context::getString)

        assertEquals(
            listOf(
                context.getString(R.string.shortcut_downloads),
                context.getString(R.string.shortcut_documents),
                context.getString(R.string.shortcut_pictures),
            ),
            shortcuts.map { it.label },
        )
        assertEquals(File(root, "Download").path, shortcuts.first().path)
    }

    @Test
    fun emptyRootHasNoShortcuts() {
        val context: Context = ApplicationProvider.getApplicationContext()
        assertEquals(
            emptyList<StorageShortcut>(),
            StorageShortcuts.existing(temp.newFolder("empty").path, context::getString),
        )
    }
}
