package com.crowleysimon.files.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

data class FileIdentity(val encoded: String)

/**
 * Only a usable file-system identity may authorize recovery or source deletion.
 * Missing attributes, null keys and special files are never represented by a
 * default value which could compare equal after a file was replaced.
 */
fun captureIdentity(file: File, expectedDirectory: Boolean? = null): FileIdentity {
    val attributes = Files.readAttributes(
        file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS,
    )
    return identityFromAttributes(attributes, expectedDirectory)
}

internal fun identityFromAttributes(attributes: BasicFileAttributes, expectedDirectory: Boolean? = null): FileIdentity {
    val key = attributes.fileKey()?.toString()
        ?.takeUnless { it.isBlank() || it == "null" }
        ?: throw IOException("File identity key is unavailable")
    val regular = attributes.isRegularFile
    val directory = attributes.isDirectory
    if (regular == directory || (expectedDirectory != null && expectedDirectory != directory)) {
        throw IOException("File identity has the wrong type")
    }
    return FileIdentity(
        encoded = "$key|${attributes.size()}|${attributes.lastModifiedTime().toMillis()}|$regular",
    )
}

fun identityMatches(file: File, expected: String, expectedDirectory: Boolean? = null): Boolean = runCatching {
    captureIdentity(file, expectedDirectory).encoded == expected
}.getOrDefault(false)
