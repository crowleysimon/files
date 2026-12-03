package com.crowleysimon.files.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MimeTypesTest {
    @Test
    fun extensionsMapToCommonTypes() {
        assertEquals("image/jpeg", MimeTypes.forName("IMG_2026.JPG"))
        assertEquals("application/pdf", MimeTypes.forName("statement.pdf"))
        assertEquals("application/vnd.android.package-archive", MimeTypes.forName("app.apk"))
        assertEquals("application/octet-stream", MimeTypes.forName("mystery"))
    }

    @Test
    fun directoriesAreTheirOwnType() {
        val folder = entry("Documents", isDirectory = true)
        assertEquals(MimeTypes.DIRECTORY, MimeTypes.forFile(folder))
        assertEquals(FileKind.FOLDER, MimeTypes.kind(folder))
        assertEquals("DIR", MimeTypes.badge(folder))
    }

    @Test
    fun kindsCoverTheUsefulClasses() {
        assertEquals(FileKind.IMAGE, MimeTypes.kind(entry("a.png")))
        assertEquals(FileKind.VIDEO, MimeTypes.kind(entry("a.mp4")))
        assertEquals(FileKind.AUDIO, MimeTypes.kind(entry("a.mp3")))
        assertEquals(FileKind.ARCHIVE, MimeTypes.kind(entry("a.zip")))
        assertEquals(FileKind.PDF, MimeTypes.kind(entry("a.pdf")))
        assertEquals(FileKind.TEXT, MimeTypes.kind(entry("a.txt")))
        assertEquals(FileKind.APK, MimeTypes.kind(entry("a.apk")))
        assertEquals(FileKind.FILE, MimeTypes.kind(entry("a.bin")))
        assertTrue(MimeTypes.badge(entry("archive.tar.gz")) == "GZ")
    }

    private fun entry(name: String, isDirectory: Boolean = false) = FileEntry(
        path = "/storage/emulated/0/$name",
        name = name,
        isDirectory = isDirectory,
        size = 1,
        modifiedAt = 0,
        addedAt = 0,
        mimeType = MimeTypes.forName(name),
        isHidden = false,
    )
}
