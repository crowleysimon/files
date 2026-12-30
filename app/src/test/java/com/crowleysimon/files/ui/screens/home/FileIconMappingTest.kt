package com.crowleysimon.files.ui.screens.home

import com.crowleysimon.family.ui.icons.FamilyIcons
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.MimeTypes
import org.junit.Assert.assertSame
import org.junit.Test

class FileIconMappingTest {
    private fun entry(name: String) = FileEntry(
        name = name,
        path = name,
        isDirectory = false,
        size = 0L,
        modifiedAt = 0L,
        addedAt = 0L,
        mimeType = MimeTypes.forName(name),
        isHidden = false,
    )

    @Test
    fun `video files use the video icon while images keep the image icon`() {
        assertSame(FamilyIcons.FileVideo, fileIconForEntry(entry("clip.mp4")))
        assertSame(FamilyIcons.FileImage, fileIconForEntry(entry("photo.jpg")))
    }
}
