package com.crowleysimon.files.data

import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Canonical, current-volume containment for every raw-path mutation/grant. */
@Singleton
class StorageRootPolicy @Inject constructor(private val locations: StorageLocations) {
    fun roots(): List<File> = locations.roots().mapNotNull { root ->
        runCatching { File(root.path).canonicalFile }.getOrNull()
    }.distinctBy { it.path }

    fun requireRoots(): List<File> = roots().ifEmpty { throw StorageUnavailableException() }

    fun contain(file: File, allowRoot: Boolean = true): File {
        val path = runCatching { file.canonicalFile }.getOrElse { throw OutsideStorageException() }
        val roots = requireRoots()
        val allowed = roots.any { root ->
            path.toPath().startsWith(root.toPath()) && (allowRoot || path != root)
        }
        if (!allowed) throw OutsideStorageException()
        return path
    }

    fun source(file: File): File = contain(file, allowRoot = false)
    fun destination(file: File): File = contain(file)
}

class StorageUnavailableException : java.io.IOException("No approved storage roots are available")
class OutsideStorageException : java.io.IOException("Path is a storage root or outside approved storage roots")
