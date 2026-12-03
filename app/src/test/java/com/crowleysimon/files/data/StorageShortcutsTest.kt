package com.crowleysimon.files.data

import com.crowleysimon.files.domain.StorageShortcut
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StorageShortcutsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun onlyExistingTopLevelFoldersBecomeShortcuts() {
        val root = temp.newFolder("storage")
        File(root, "Download").mkdir()
        File(root, "Documents").mkdir()
        File(root, "Pictures").mkdir()
        File(root, "NotAFolder").writeText("x")

        val shortcuts = StorageShortcuts.existing(root.path)

        assertEquals(listOf("Downloads", "Documents", "Pictures"), shortcuts.map { it.label })
        assertEquals(File(root, "Download").path, shortcuts.first().path)
    }

    @Test
    fun emptyRootHasNoShortcuts() {
        assertEquals(emptyList<StorageShortcut>(), StorageShortcuts.existing(temp.newFolder("empty").path))
    }
}
