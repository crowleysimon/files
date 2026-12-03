package com.crowleysimon.files.domain

data class StorageRoot(
    val id: String,
    val label: String,
    val path: String,
    val removable: Boolean,
)

data class StorageShortcut(
    val label: String,
    val path: String,
)

data class StorageUsage(
    val root: StorageRoot,
    val totalBytes: Long,
    val freeBytes: Long,
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)
}
