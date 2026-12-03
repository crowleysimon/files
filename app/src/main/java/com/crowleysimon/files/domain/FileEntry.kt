package com.crowleysimon.files.domain

import java.util.Locale

/** A file or directory as the UI needs it. Paths are absolute. */
data class FileEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modifiedAt: Long,
    val addedAt: Long,
    val mimeType: String,
    val isHidden: Boolean,
) {
    val parentPath: String?
        get() = path.substringBeforeLast('/', "").ifEmpty { null }

    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase(Locale.ROOT)
}

enum class FileKind {
    FOLDER,
    IMAGE,
    VIDEO,
    AUDIO,
    TEXT,
    PDF,
    ARCHIVE,
    APK,
    DOCUMENT,
    FILE,
}
