package com.crowleysimon.files.data

import com.crowleysimon.files.di.IoDispatcher
import com.crowleysimon.files.domain.FileDetails
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.FileSort
import com.crowleysimon.files.domain.MimeTypes
import com.crowleysimon.files.domain.PickerMimeFilter
import com.crowleysimon.files.domain.RecentFile
import com.crowleysimon.files.domain.SortMode
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.domain.StorageShortcut
import com.crowleysimon.files.domain.StorageUsage
import java.io.File
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@Singleton
class FileRepository @Inject constructor(
    private val locations: StorageLocations,
    private val recentMedia: MediaStoreRecentSource,
    private val recentOpens: RecentOpenDao,
    private val clock: Clock,
    @IoDispatcher private val io: CoroutineDispatcher,
    private val rootPolicy: StorageRootPolicy = StorageRootPolicy(locations),
) {
    suspend fun roots(): List<StorageRoot> = withContext(io) { locations.roots() }
    suspend fun shortcuts(root: StorageRoot): List<StorageShortcut> = withContext(io) { locations.shortcuts(root) }
    suspend fun usage(root: StorageRoot): StorageUsage? = withContext(io) { locations.usage(root) }

    suspend fun list(path: String, mode: SortMode, ascending: Boolean, showHidden: Boolean): ListingResult = withContext(io) {
        val directory = try { rootPolicy.contain(File(path)) } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled
        } catch (_: Exception) { return@withContext ListingResult(error = ListingError.Unavailable) }
        if (!directory.isDirectory) return@withContext ListingResult(error = ListingError.NotDirectory)
        val children = directory.listFiles() ?: return@withContext ListingResult(error = ListingError.Unreadable)
        ListingResult(FileSort.entries(children.map(::entryFor), mode, ascending, showHidden))
    }

    suspend fun stat(path: String): FileEntry? = withContext(io) {
        val file = File(path); if (!file.exists()) null else entryFor(file)
    }

    suspend fun details(path: String): FileDetails? = withContext(io) {
        val file = File(path)
        if (!file.exists()) return@withContext null
        FileDetails(entryFor(file), file.canRead(), file.canWrite(), if (file.isDirectory) file.listFiles()?.size else null)
    }

    suspend fun search(query: String, scopePath: String?, mimeFilter: List<String>, showHidden: Boolean, limit: Int = 200): SearchResult = withContext(io) {
        val needle = query.trim()
        if (needle.isEmpty() || limit <= 0) return@withContext SearchResult()
        val found = LinkedHashMap<String, FileEntry>()
        var truncated = false
        var unreadable = false
        if (scopePath != null) {
            val directory = try {
                rootPolicy.contain(File(scopePath))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return@withContext SearchResult(error = ListingError.Unavailable)
            }
            if (!directory.isDirectory) return@withContext SearchResult(error = ListingError.NotDirectory)
            val traversed = Traversal.search(directory, needle, limit, limit * INSPECTIONS_PER_RESULT,
                showHidden = showHidden, approve = { file -> runCatching { rootPolicy.contain(file) }.getOrNull() })
            traversed.files.filter { it.isFile }.map(::entryFor)
                .filter { PickerMimeFilter.matches(it.mimeType, mimeFilter) }.forEach { found[it.path] = it }
            truncated = traversed.truncated
            unreadable = traversed.unreadable
        } else {
            val mediaPage = recentMedia.searchPage(needle, limit * 2)
            truncated = mediaPage.atLimit
            mediaPage.items.forEach { item ->
                if (item.name.startsWith(".") && !showHidden) return@forEach
                val file = File(item.path)
                if (!file.isFile) return@forEach
                val entry = entryFor(file).copy(size = item.size, modifiedAt = item.modifiedAt,
                    addedAt = item.addedAt, mimeType = item.mimeType.ifBlank { MimeTypes.forName(item.name) })
                if (PickerMimeFilter.matches(entry.mimeType, mimeFilter)) found[entry.path] = entry
            }
        }
        val entries = FileSort.entries(found.values.toList(), SortMode.NAME, true, showHidden = true).take(limit)
        SearchResult(entries, truncated || unreadable || found.size > limit,
            error = ListingError.Unreadable.takeIf { unreadable })
    }

    suspend fun recents(limit: Int = 200, mimeFilter: List<String>? = null): List<RecentFile> = withContext(io) {
        if (limit <= 0) return@withContext emptyList()
        val wanted = mimeFilter ?: emptyList()
        val opens = mutableListOf<RecentOpenEntity>()
        val stale = mutableListOf<String>()
        var offset = 0
        while (opens.size < MAX_VISIBLE_OPENS && offset < RecentOpenDao.MAX_RECENT_ROWS) {
            val rows = recentOpens.recent(HISTORY_PAGE, offset)
            rows.forEach { open ->
                val file = File(open.path)
                if (!file.isFile) stale += open.path
                else if (PickerMimeFilter.matches(MimeTypes.forName(file.name), wanted)) opens += open
            }
            offset += rows.size
            if (rows.size < HISTORY_PAGE) break
        }
        if (stale.isNotEmpty()) recentOpens.deletePaths(stale)

        val media = recentMedia.recentPage(minOf(limit * 4, MAX_VISIBLE_OPENS))
        val openedByPath = opens.associateBy(RecentOpenEntity::path)
        val byPath = LinkedHashMap<String, RecentFile>()
        media.items.forEach { item ->
            val file = File(item.path)
            if (!file.isFile) return@forEach
            byPath[item.path] = RecentFile(item.path, item.name, item.size, item.modifiedAt,
                item.addedAt, openedByPath[item.path]?.openedAt ?: 0L,
                item.mimeType.ifBlank { MimeTypes.forName(item.name) })
        }
        opens.forEach { open ->
            if (byPath.containsKey(open.path)) return@forEach
            val entry = entryFor(File(open.path))
            byPath[entry.path] = RecentFile(entry.path, entry.name, entry.size, entry.modifiedAt,
                entry.addedAt, open.openedAt, entry.mimeType)
        }
        byPath.values.asSequence().filter { PickerMimeFilter.matches(it.mimeType, wanted) }
            .filterNot { it.name.startsWith(".") }
            .sortedWith(compareByDescending<RecentFile> { it.sortAt }.thenByDescending { it.addedAt }
                .thenComparator { a, b -> FileSort.naturalCompare(a.name, b.name) })
            .take(limit).toList()
    }

    suspend fun recordOpen(paths: List<String>, at: Long = clock.millis()) {
        recentOpens.upsertBatch(paths.distinct().mapIndexed { index, path -> RecentOpenEntity(path, at + index) })
    }

    private fun entryFor(file: File) = FileEntry(file.absolutePath, file.name, file.isDirectory,
        if (file.isDirectory) 0 else file.length(), file.lastModified(), file.lastModified(),
        if (file.isDirectory) MimeTypes.DIRECTORY else MimeTypes.forName(file.name), file.name.startsWith("."))

    private companion object {
        const val INSPECTIONS_PER_RESULT = 20
        const val HISTORY_PAGE = 100
        const val MAX_VISIBLE_OPENS = 600
    }
}
