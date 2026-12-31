package com.crowleysimon.files.data

import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.FileSort
import com.crowleysimon.files.domain.SortMode
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.testing.FakeMediaStoreRecentSource
import com.crowleysimon.files.testing.FakeRecentOpenDao
import com.crowleysimon.files.testing.FakeStorageLocations
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileRepositoryTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var media: FakeMediaStoreRecentSource
    private lateinit var opens: FakeRecentOpenDao
    private lateinit var repository: FileRepository

    @Before
    fun setUp() {
        root = temp.newFolder("storage")
        media = FakeMediaStoreRecentSource()
        opens = FakeRecentOpenDao()
        repository = FileRepository(
            locations = FakeStorageLocations(listOf(StorageRoot("primary", "Internal", root.path, false))),
            recentMedia = media,
            recentOpens = opens,
            clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC),
            io = Dispatchers.Unconfined,
        )
    }

    @Test
    fun listingSortsFoldersFirstAndHidesDotFilesByDefault() = runBlocking {
        File(root, "Images").mkdir()
        File(root, "b.txt").writeText("b")
        File(root, "a.txt").writeText("a")
        File(root, ".hidden").writeText("h")

        val visible = repository.list(root.path, SortMode.NAME, ascending = true, showHidden = false)
        assertEquals(listOf("Images", "a.txt", "b.txt"), visible.entries.map { it.name })
        assertEquals(1, visible.entries.first { it.name == "a.txt" }.size)

        val all = repository.list(root.path, SortMode.NAME, ascending = true, showHidden = true)
        assertEquals(listOf("Images", ".hidden", "a.txt", "b.txt"), all.entries.map { it.name })
    }

    @Test
    fun missingOrNonDirectoryListingIsEmpty() = runBlocking {
        assertEquals(emptyList<FileEntry>(), repository.list(File(root, "nope").path, SortMode.NAME, true, false).entries)
        File(root, "file.txt").writeText("x")
        assertEquals(emptyList<FileEntry>(), repository.list(File(root, "file.txt").path, SortMode.NAME, true, false).entries)
    }

    @Test
    fun searchInAFolderIsRecursiveAndCanFilterByMime() = runBlocking {
        File(root, "notes").mkdir()
        File(root, "notes/a.txt").writeText("a")
        File(root, "notes/sub").mkdir()
        File(root, "notes/sub/ab.pdf").writeText("b")
        File(root, "elsewhere").mkdir()
        File(root, "elsewhere/a.txt").writeText("c")

        val all = repository.search("a", root.path, emptyList(), showHidden = false, limit = 20).items
        assertEquals(setOf("a.txt", "ab.pdf"), all.map { it.name }.toSet())

        val pdfs = repository.search("a", root.path, listOf("application/pdf"), showHidden = false, limit = 20).items
        assertEquals(listOf("ab.pdf"), pdfs.map { it.name })
    }

    @Test
    fun globalSearchUsesMediaStoreAndRequiresExistingFiles() = runBlocking {
        val existing = File(root, "global.txt").apply { writeText("x") }
        media.searchFiles = listOf(
            RecentMediaFile(existing.path, "global.txt", 1, 100, 100, "text/plain"),
            RecentMediaFile(File(root, "gone.txt").path, "global-gone.txt", 1, 100, 100, "text/plain"),
        )

        val results = repository.search("global", null, emptyList(), showHidden = false, limit = 20).items

        assertEquals(listOf("global.txt"), results.map { it.name })
    }

    @Test
    fun recentsMergeMediaAndOpensAndDropMissingFiles() = runBlocking {
        val newFile = File(root, "new.txt").apply { writeText("n"); setLastModified(1_000) }
        val oldFile = File(root, "old.txt").apply { writeText("o"); setLastModified(500) }
        val openedFile = File(root, "opened.txt").apply { writeText("p"); setLastModified(200) }
        File(root, "gone.txt")
        File(root, "folder").mkdir()
        media.recentFiles = listOf(
            RecentMediaFile(newFile.path, "new.txt", 1, 1_000, 900, "text/plain"),
            RecentMediaFile(oldFile.path, "old.txt", 1, 500, 400, "text/plain"),
            RecentMediaFile(File(root, "gone.txt").path, "gone.txt", 1, 800, 800, "text/plain"),
            RecentMediaFile(File(root, "folder").path, "folder", 0, 900, 900, ""),
        )
        opens.upsert(RecentOpenEntity(newFile.path, 1_500))
        opens.upsert(RecentOpenEntity(openedFile.path, 2_000))

        val recents = repository.recents(limit = 20)

        assertEquals(listOf("opened.txt", "new.txt", "old.txt"), recents.map { it.name })
        assertEquals(2_000, recents.first { it.name == "opened.txt" }.openedAt)
        assertEquals(1_500, recents.first { it.name == "new.txt" }.openedAt)
    }

    @Test
    fun recentsApplyThePickerMimeFilter() = runBlocking {
        val image = File(root, "photo.png").apply { writeText("p") }
        val pdf = File(root, "doc.pdf").apply { writeText("d") }
        media.recentFiles = listOf(
            RecentMediaFile(image.path, "photo.png", 1, 100, 100, "image/png"),
            RecentMediaFile(pdf.path, "doc.pdf", 1, 90, 90, "application/pdf"),
        )

        val images = repository.recents(limit = 20, mimeFilter = listOf("image/*"))

        assertEquals(listOf("photo.png"), images.map { it.name })
    }

    @Test
    fun statReturnsNullForMissingAndDetailsForExisting() = runBlocking {
        assertNull(repository.stat(File(root, "missing").path))
        val file = File(root, "details.txt").apply { writeText("hello") }
        val entry = repository.stat(file.path)
        assertNotNull(entry)
        assertEquals("details.txt", entry!!.name)
        assertEquals(5, entry.size)
        assertEquals("text/plain", entry.mimeType)
    }

    @Test
    fun naturalSortMatchesTheDomainHelper() {
        assertEquals(true, FileSort.naturalCompare("a2", "a10") < 0)
    }
}
