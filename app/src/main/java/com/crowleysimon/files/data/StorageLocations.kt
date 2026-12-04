package com.crowleysimon.files.data

import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import com.crowleysimon.files.R
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.domain.StorageShortcut
import com.crowleysimon.files.domain.StorageUsage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

interface StorageLocations {
    fun roots(): List<StorageRoot>
    fun shortcuts(root: StorageRoot): List<StorageShortcut>
    fun usage(root: StorageRoot): StorageUsage?
}

@Singleton
class AndroidStorageLocations @Inject constructor(
    @ApplicationContext private val context: Context,
) : StorageLocations {
    override fun roots(): List<StorageRoot> {
        val byPath = linkedMapOf<String, StorageRoot>()
        val storageManager = context.getSystemService(StorageManager::class.java)

        storageManager?.storageVolumes?.forEach { volume ->
            val directory = volume.directory
            if (directory != null && directory.exists() && directory.isDirectory) {
                byPath.putIfAbsent(directory.absolutePath, volume.toRoot(directory))
            }
        }

        val primary = Environment.getExternalStorageDirectory()
        if (primary.exists() && primary.isDirectory) {
            byPath.putIfAbsent(
                primary.absolutePath,
                StorageRoot(
                    "primary",
                    context.getString(R.string.storage_internal_label),
                    primary.absolutePath,
                    removable = false,
                ),
            )
        }

        // A removable volume can be missing from storageVolumes on some GSIs.
        context.getExternalFilesDirs(null).filterNotNull().drop(1).forEach { appDir ->
            val rootPath = appDir.absolutePath.substringBefore("/Android/data/")
            if (rootPath.startsWith("/storage/")) {
                val directory = File(rootPath)
                if (directory.isDirectory) {
                    byPath.putIfAbsent(
                        directory.absolutePath,
                        StorageRoot(
                            id = "removable-${directory.name}",
                            label = context.getString(R.string.storage_removable_label),
                            path = directory.absolutePath,
                            removable = true,
                        ),
                    )
                }
            }
        }

        return byPath.values.sortedWith(
            compareByDescending<StorageRoot> { it.id == "primary" }.thenBy { it.label },
        )
    }

    override fun shortcuts(root: StorageRoot): List<StorageShortcut> =
        StorageShortcuts.existing(root.path, context::getString)

    override fun usage(root: StorageRoot): StorageUsage? {
        return try {
            val stat = android.os.StatFs(root.path)
            StorageUsage(root, totalBytes = stat.totalBytes, freeBytes = stat.availableBytes)
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun StorageVolume.toRoot(directory: File): StorageRoot {
        val primary = isPrimary
        val label = if (primary) {
            context.getString(R.string.storage_internal_label)
        } else {
            getDescription(context).ifBlank { context.getString(R.string.storage_removable_label) }
        }
        val id = if (primary) "primary" else (uuid ?: "removable-${directory.name}")
        return StorageRoot(id, label, directory.absolutePath, removable = !primary)
    }
}
