package com.crowleysimon.files.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FileSortTest {
    private val entries = listOf(
        entry("z.txt", size = 1, modified = 100),
        entry("a10.txt", size = 3, modified = 300),
        entry("a2.txt", size = 2, modified = 200),
        entry(".hidden", size = 4, modified = 400, hidden = true),
        entry("Folder", isDirectory = true, size = 0, modified = 50),
        entry("archive.zip", size = 5, modified = 500),
    )

    @Test
    fun foldersStayFirstAndHiddenIsFiltered() {
        val sorted = FileSort.entries(entries, SortMode.NAME, ascending = true, showHidden = false)
        assertEquals(listOf("Folder", "a2.txt", "a10.txt", "archive.zip", "z.txt"), sorted.map { it.name })
    }

    @Test
    fun hiddenAppearsWhenRequested() {
        val sorted = FileSort.entries(entries, SortMode.NAME, ascending = true, showHidden = true)
        assertEquals(".hidden", sorted[1].name)
        assertEquals(listOf("Folder", ".hidden", "a2.txt", "a10.txt", "archive.zip", "z.txt"), sorted.map { it.name })
    }

    @Test
    fun dateAndSizeDirectionsApplyWithinGroups() {
        val byDate = FileSort.entries(entries, SortMode.DATE, ascending = false, showHidden = false)
        assertEquals(listOf("Folder", "archive.zip", "a10.txt", "a2.txt", "z.txt"), byDate.map { it.name })

        val bySize = FileSort.entries(entries, SortMode.SIZE, ascending = true, showHidden = false)
        assertEquals(listOf("Folder", "z.txt", "a2.txt", "a10.txt", "archive.zip"), bySize.map { it.name })
    }

    @Test
    fun typeSortUsesExtensionThenName() {
        val sorted = FileSort.entries(entries, SortMode.TYPE, ascending = true, showHidden = false)
        assertEquals(listOf("Folder", "a2.txt", "a10.txt", "z.txt", "archive.zip"), sorted.map { it.name })
    }

    @Test
    fun namesWithNumbersSortNaturally() {
        assertEquals(true, FileSort.naturalCompare("a2", "a10") < 0)
        assertEquals(true, FileSort.naturalCompare("File 2", "file 10") < 0)
        assertEquals(0, FileSort.naturalCompare("Same", "same"))
    }

    private fun entry(
        name: String,
        isDirectory: Boolean = false,
        size: Long = 0,
        modified: Long = 0,
        hidden: Boolean = name.startsWith("."),
    ) = FileEntry(
        path = "/storage/emulated/0/$name",
        name = name,
        isDirectory = isDirectory,
        size = size,
        modifiedAt = modified,
        addedAt = modified,
        mimeType = MimeTypes.forName(name),
        isHidden = hidden,
    )
}
