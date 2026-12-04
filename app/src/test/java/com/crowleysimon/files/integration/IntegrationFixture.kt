package com.crowleysimon.files.integration

import android.content.Intent
import android.os.StatFs
import com.crowleysimon.files.data.MediaStoreRecentSource
import com.crowleysimon.files.data.RecentMediaFile
import com.crowleysimon.files.data.StorageAccess
import com.crowleysimon.files.data.StorageLocations
import com.crowleysimon.files.data.StorageShortcuts
import com.crowleysimon.files.domain.MimeTypes
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.domain.StorageShortcut
import com.crowleysimon.files.domain.StorageUsage
import java.io.File

/**
 * The real Activity boots its Hilt graph before a test method can seed anything.
 * The fixture is created while the test instance is constructed, before JUnit
 * applies the rules, so these volatile values are ready when the graph resolves.
 */
object IntegrationEnvironment {
    @Volatile
    private var root: File? = null

    @Volatile
    private var recentFiles: List<RecentMediaFile> = emptyList()

    val storageLocations = object : StorageLocations {
        override fun roots(): List<StorageRoot> {
            val path = requireNotNull(root) { "IntegrationFixture is not installed" }
            return listOf(StorageRoot("primary", "Test storage", path.absolutePath, removable = false))
        }

        override fun shortcuts(root: StorageRoot): List<StorageShortcut> =
            StorageShortcuts.existing(root.path) { resId ->
                when (resId) {
                    com.crowleysimon.files.R.string.shortcut_downloads -> "Downloads"
                    com.crowleysimon.files.R.string.shortcut_documents -> "Documents"
                    com.crowleysimon.files.R.string.shortcut_pictures -> "Pictures"
                    com.crowleysimon.files.R.string.shortcut_music -> "Music"
                    com.crowleysimon.files.R.string.shortcut_movies -> "Movies"
                    com.crowleysimon.files.R.string.shortcut_dcim -> "DCIM"
                    else -> "Shortcut"
                }
            }

        override fun usage(root: StorageRoot): StorageUsage? = try {
            val stat = StatFs(root.path)
            StorageUsage(root, totalBytes = stat.totalBytes, freeBytes = stat.availableBytes)
        } catch (_: Exception) {
            null
        }
    }

    val mediaStore = object : MediaStoreRecentSource {
        override suspend fun recent(limit: Int): List<RecentMediaFile> = recentFiles.take(limit)

        override suspend fun search(query: String, limit: Int): List<RecentMediaFile> =
            recentFiles.filter { it.name.contains(query, ignoreCase = true) }.take(limit)
    }

    val storageAccess = object : StorageAccess {
        override fun hasAccess(): Boolean = true

        override fun settingsIntent(): Intent = Intent("com.crowleysimon.files.TEST_SETTINGS")
    }

    fun install(root: File, files: List<File>) {
        this.root = root
        recentFiles = files.map { file ->
            val modified = file.lastModified()
            RecentMediaFile(
                path = file.absolutePath,
                name = file.name,
                size = file.length(),
                modifiedAt = modified,
                addedAt = modified,
                mimeType = MimeTypes.forName(file.name),
            )
        }
    }
}

class IntegrationFixture {
    val root: File = File(
        android.os.Environment.getExternalStorageDirectory(),
        "files-integration-${System.nanoTime()}",
    ).apply { mkdirs() }

    val documents: File = File(root, "Documents").apply { mkdirs() }
    val downloads: File = File(root, "Download").apply { mkdirs() }
    val sub: File = File(documents, "sub").apply { mkdirs() }

    val one: File = write("one.txt", "one")
    val two: File = write("two.txt", "two")
    val note: File = write("Documents/note.md", "# note")
    val report: File = write("Documents/report.txt", "report")
    val photo: File = write("photo.jpg", "not really a jpeg")
    val archive: File = write("archive.zip", "zip")

    init {
        val now = System.currentTimeMillis()
        listOf(one, note, photo).forEachIndexed { index, file ->
            file.setLastModified(now - index * 1_000L)
        }
        IntegrationEnvironment.install(root, listOf(one, note, photo))
    }

    fun file(relative: String): File = File(root, relative)

    private fun write(relative: String, content: String): File {
        val file = File(root, relative)
        file.parentFile?.mkdirs()
        file.writeText(content)
        return file
    }
}
