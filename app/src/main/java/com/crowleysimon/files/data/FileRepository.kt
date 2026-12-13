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
import java.nio.file.Files
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@Singleton
class FileRepository @Inject constructor(
    private val locations: StorageLocations,
    private val recentMedia: MediaStoreRecentSource,
    private val recentOpens: RecentOpenDao,
    private val clock: Clock,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun roots(): List<StorageRoot> = withContext(io) { locations.roots() }

    suspend fun shortcuts(root: StorageRoot): List<StorageShortcut> =
        withContext(io) { locations.shortcuts(root) }

    suspend fun usage(root: StorageRoot): StorageUsage? = withContext(io) { locations.usage(root) }

    suspend fun list(
        path: String,
        mode: SortMode,
        ascending: Boolean,
        showHidden: Boolean,
    ): List<FileEntry> = withContext(io) {
        val directory = File(path)
        if (!directory.isDirectory) return@withContext emptyList()
        val children = directory.listFiles() ?: return@withContext emptyList()
        FileSort.entries(children.map(::entryFor), mode, ascending, showHidden)
    }

    suspend fun stat(path: String): FileEntry? = withContext(io) {
        val file = File(path)
        if (!file.exists()) null else entryFor(file)
    }

    suspend fun details(path: String): FileDetails? = withContext(io) {
        val file = File(path)
        if (!file.exists()) return@withContext null
        FileDetails(
            entry = entryFor(file),
            readable = file.canRead(),
            writable = file.canWrite(),
            childCount = if (file.isDirectory) file.listFiles()?.size else null,
        )
    }

    suspend fun search(
        query: String,
        scopePath: String?,
        mimeFilter: List<String>,
        showHidden: Boolean,
        limit: Int = 200,
    ): List<FileEntry> = withContext(io) {
        val needle = query.trim()
        if (needle.isEmpty() || limit <= 0) return@withContext emptyList()
        val found = LinkedHashMap<String, FileEntry>()
        if (scopePath != null) {
            searchLocal(File(scopePath), needle, mimeFilter, showHidden, limit)
                .forEach { found[it.path] = it }
        } else {
            searchMedia(needle, mimeFilter, showHidden, limit)
                .forEach { found[it.path] = it }
        }
        FileSort.entries(found.values.toList(), SortMode.NAME, ascending = true, showHidden = true)
            .take(limit)
    }

    suspend fun recents(
        limit: Int = 200,
        mimeFilter: List<String>? = null,
    ): List<RecentFile> = withContext(io) {
        if (limit <= 0) return@withContext emptyList()
        val media = recentMedia.recent(limit * 2)
        val opens = recentOpens.all()
        val openedByPath = opens.associateBy(RecentOpenEntity::path)
        val byPath = LinkedHashMap<String, RecentFile>()

        media.forEach { item ->
            val file = File(item.path)
            if (!file.isFile) return@forEach
            byPath[item.path] = RecentFile(
                path = item.path,
                name = item.name,
                size = item.size,
                modifiedAt = item.modifiedAt,
                addedAt = item.addedAt,
                openedAt = openedByPath[item.path]?.openedAt ?: 0L,
                mimeType = item.mimeType.ifBlank { MimeTypes.forName(item.name) },
            )
        }

        opens.forEach { open ->
            if (byPath.containsKey(open.path)) return@forEach
            val file = File(open.path)
            if (!file.isFile) return@forEach
            val entry = entryFor(file)
            byPath[entry.path] = RecentFile(
                path = entry.path,
                name = entry.name,
                size = entry.size,
                modifiedAt = entry.modifiedAt,
                addedAt = entry.addedAt,
                openedAt = open.openedAt,
                mimeType = entry.mimeType,
            )
        }

        val wanted = mimeFilter ?: emptyList()
        byPath.values
            .asSequence()
            .filter { PickerMimeFilter.matches(it.mimeType, wanted) }
            .filterNot { it.name.startsWith(".") }
            .sortedWith(
                compareByDescending<RecentFile> { it.sortAt }
                    .thenByDescending { it.addedAt }
                    .thenComparator { a, b -> FileSort.naturalCompare(a.name, b.name) },
            )
            .take(limit)
            .toList()
    }

    suspend fun recordOpen(paths: List<String>, at: Long = clock.millis()) {
        paths.distinct().forEach { path -> recentOpens.upsert(RecentOpenEntity(path, at)) }
    }

    private fun searchLocal(
        scope: File,
        needle: String,
        mimeFilter: List<String>,
        showHidden: Boolean,
        limit: Int,
    ): List<FileEntry> {
        if (!scope.isDirectory) return emptyList()
        val results = mutableListOf<FileEntry>()
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(scope to 0)
        var inspected = 0
        val maxInspected = limit * 20
        while (queue.isNotEmpty() && results.size < limit && inspected < maxInspected) {
            val (directory, depth) = queue.removeFirst()
            val children = directory.listFiles() ?: continue
            for (child in children) {
                inspected++
                if (inspected > maxInspected) break
                if (child.name.startsWith(".") && !showHidden) continue
                if (child.isDirectory) {
                    if (depth < MAX_SEARCH_DEPTH && !Files.isSymbolicLink(child.toPath())) {
                        queue.add(child to depth + 1)
                    }
                } else if (child.isFile && child.name.contains(needle, ignoreCase = true)) {
                    val entry = entryFor(child)
                    if (PickerMimeFilter.matches(entry.mimeType, mimeFilter)) results += entry
                }
            }
        }
        return results
    }

    private suspend fun searchMedia(
        needle: String,
        mimeFilter: List<String>,
        showHidden: Boolean,
        limit: Int,
    ): List<FileEntry> {
        val results = LinkedHashMap<String, FileEntry>()
        recentMedia.search(needle, limit * 2).forEach { item ->
            if (item.name.startsWith(".") && !showHidden) return@forEach
            val file = File(item.path)
            if (!file.isFile) return@forEach
            val entry = entryFor(file).copy(
                size = item.size,
                modifiedAt = item.modifiedAt,
                addedAt = item.addedAt,
                mimeType = item.mimeType.ifBlank { MimeTypes.forName(item.name) },
            )
            if (PickerMimeFilter.matches(entry.mimeType, mimeFilter)) {
                results[entry.path] = entry
            }
        }
        return results.values.toList()
    }

    private fun entryFor(file: File): FileEntry {
        val name = file.name
        val directory = file.isDirectory
        return FileEntry(
            path = file.absolutePath,
            name = name,
            isDirectory = directory,
            size = if (directory) 0 else file.length(),
            modifiedAt = file.lastModified(),
            addedAt = file.lastModified(),
            mimeType = if (directory) MimeTypes.DIRECTORY else MimeTypes.forName(name),
            isHidden = name.startsWith("."),
        )
    }

    private companion object {
        const val MAX_SEARCH_DEPTH = 6
    }
}
