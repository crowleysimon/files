package com.crowleysimon.files.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/** Bounded breadth-first traversal. Symbolic links are emitted but never followed. */
object Traversal {
    data class Result(val files: List<File>, val truncated: Boolean, val unreadable: Boolean = false)

    /** [approve] must enforce canonical containment for every non-link emitted child. */
    suspend fun search(
        root: File,
        needle: String,
        limit: Int,
        maxVisited: Int,
        maxDepth: Int = 6,
        showHidden: Boolean,
        approve: (File) -> File?,
        isCancelled: () -> Boolean = { false },
    ): Result {
        if (limit <= 0 || maxVisited <= 0) return Result(emptyList(), false)
        val matches = LinkedHashMap<String, File>()
        val queue = ArrayDeque<Pair<File, Int>>()
        queue += root to 0
        var visited = 0
        var truncated = false
        var unreadable = false
        while (queue.isNotEmpty() && matches.size < limit && !truncated) {
            coroutineContext.ensureActive()
            if (isCancelled()) throw SearchCancelledException()
            val (directory, depth) = queue.removeFirst()
            if (!withinCanonical(directory, root)) continue
            val children = try {
                Files.newDirectoryStream(directory.toPath()).use { stream ->
                    for (childPath in stream) {
                        coroutineContext.ensureActive()
                        if (isCancelled()) throw SearchCancelledException()
                        if (visited >= maxVisited) { truncated = true; break }
                        visited++
                        val child = childPath.toFile()
                        if (!child.name.startsWith(".") || showHidden) {
                            when {
                                Files.isSymbolicLink(child.toPath()) -> {
                                    if (child.name.contains(needle, ignoreCase = true)) approve(child)?.let {
                                        matches[it.absolutePath] = it
                                    }
                                }
                                else -> approve(child)?.let { approved ->
                                    if (child.name.contains(needle, ignoreCase = true)) matches[approved.absolutePath] = approved
                                    if (approved.isDirectory && depth < maxDepth) queue += approved to depth + 1
                                    else if (approved.isDirectory) truncated = true
                                }
                            }
                        }
                        if (matches.size >= limit) { truncated = true; break }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                unreadable = true
                continue
            }
        }
        if (queue.isNotEmpty() && matches.size >= limit) truncated = true
        return Result(matches.values.take(limit), truncated, unreadable)
    }

    private fun withinCanonical(file: File, root: File): Boolean {
        val canonicalRoot = runCatching { root.canonicalFile.toPath() }.getOrNull() ?: return false
        val candidate = runCatching { file.canonicalFile.toPath() }.getOrNull() ?: return false
        return candidate.startsWith(canonicalRoot)
    }
}

class SearchCancelledException : kotlinx.coroutines.CancellationException("Search cancelled")
