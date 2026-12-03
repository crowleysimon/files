package com.crowleysimon.files.domain

data class FileDetails(
    val entry: FileEntry,
    val readable: Boolean,
    val writable: Boolean,
    val childCount: Int?,
)
