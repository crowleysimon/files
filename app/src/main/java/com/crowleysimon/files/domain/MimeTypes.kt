package com.crowleysimon.files.domain

import java.util.Locale

object MimeTypes {
    const val DIRECTORY = "vnd.android.document/directory"
    const val OCTET_STREAM = "application/octet-stream"
    const val APK = "application/vnd.android.package-archive"

    private val byExtension = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "bmp" to "image/bmp",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "svg" to "image/svg+xml",
        "mp4" to "video/mp4",
        "m4v" to "video/mp4",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
        "3gp" to "video/3gpp",
        "mov" to "video/quicktime",
        "avi" to "video/x-msvideo",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "wav" to "audio/wav",
        "flac" to "audio/flac",
        "ogg" to "audio/ogg",
        "opus" to "audio/opus",
        "aac" to "audio/aac",
        "pdf" to "application/pdf",
        "txt" to "text/plain",
        "md" to "text/markdown",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "application/xml",
        "html" to "text/html",
        "htm" to "text/html",
        "log" to "text/plain",
        "zip" to "application/zip",
        "7z" to "application/x-7z-compressed",
        "rar" to "application/vnd.rar",
        "tar" to "application/x-tar",
        "gz" to "application/gzip",
        "bz2" to "application/x-bzip2",
        "xz" to "application/x-xz",
        "apk" to APK,
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "epub" to "application/epub+zip",
        "srt" to "application/x-subrip",
    )

    fun forName(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return byExtension[extension] ?: OCTET_STREAM
    }

    fun forFile(entry: FileEntry): String {
        if (entry.isDirectory) return DIRECTORY
        val byName = forName(entry.name)
        return if (byName != OCTET_STREAM) byName else entry.mimeType.ifBlank { OCTET_STREAM }
    }

    fun kind(entry: FileEntry): FileKind {
        if (entry.isDirectory) return FileKind.FOLDER
        val mime = forFile(entry).lowercase(Locale.ROOT)
        val extension = entry.extension
        return when {
            mime == APK || extension == "apk" -> FileKind.APK
            mime.startsWith("image/") -> FileKind.IMAGE
            mime.startsWith("video/") -> FileKind.VIDEO
            mime.startsWith("audio/") -> FileKind.AUDIO
            mime == "application/pdf" -> FileKind.PDF
            extension in setOf("zip", "7z", "rar", "tar", "gz", "bz2", "xz") -> FileKind.ARCHIVE
            mime.startsWith("text/") || extension in setOf("md", "json", "xml", "csv", "log") -> FileKind.TEXT
            extension in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "epub") -> FileKind.DOCUMENT
            else -> FileKind.FILE
        }
    }

    fun badge(name: String, isDirectory: Boolean): String {
        if (isDirectory) return "DIR"
        val extension = name.substringAfterLast('.', "").uppercase(Locale.ROOT).take(4)
        if (extension.isNotEmpty()) return extension
        return when (kindForName(name)) {
            FileKind.IMAGE -> "IMG"
            FileKind.VIDEO -> "VID"
            FileKind.AUDIO -> "AUD"
            FileKind.TEXT -> "TXT"
            FileKind.PDF -> "PDF"
            FileKind.ARCHIVE -> "ZIP"
            FileKind.APK -> "APK"
            FileKind.DOCUMENT -> "DOC"
            FileKind.FOLDER -> "DIR"
            FileKind.FILE -> "FILE"
        }
    }

    fun badge(entry: FileEntry): String = badge(entry.name, entry.isDirectory)

    private fun kindForName(name: String): FileKind {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mime = forName(name)
        return when {
            mime == APK || extension == "apk" -> FileKind.APK
            mime.startsWith("image/") -> FileKind.IMAGE
            mime.startsWith("video/") -> FileKind.VIDEO
            mime.startsWith("audio/") -> FileKind.AUDIO
            mime == "application/pdf" -> FileKind.PDF
            extension in setOf("zip", "7z", "rar", "tar", "gz", "bz2", "xz") -> FileKind.ARCHIVE
            mime.startsWith("text/") || extension in setOf("md", "json", "xml", "csv", "log") -> FileKind.TEXT
            extension in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "epub") -> FileKind.DOCUMENT
            else -> FileKind.FILE
        }
    }
}
