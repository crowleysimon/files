package com.crowleysimon.files.data

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

data class FileIdentity(val encoded: String)

/** fileKey protects inode replacement; size/mtime protects regular-file content changes. */
fun captureIdentity(file: File): FileIdentity {
    val attributes = runCatching {
        Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    }.getOrNull()
    val key = attributes?.fileKey()?.toString().orEmpty()
    val regular = attributes?.isRegularFile == true
    return FileIdentity(
        encoded = "$key|${attributes?.size() ?: 0L}|${attributes?.lastModifiedTime()?.toMillis() ?: 0L}|$regular",
    )
}

fun identityMatches(file: File, expected: String): Boolean = captureIdentity(file).encoded == expected
