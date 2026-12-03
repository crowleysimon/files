package com.crowleysimon.files.data

import com.crowleysimon.files.domain.StorageShortcut
import java.io.File

/** Built-in locations that make the two promoted jobs one keypress away. */
object StorageShortcuts {
    private val definitions = listOf(
        "Downloads" to "Download",
        "Documents" to "Documents",
        "Pictures" to "Pictures",
        "Music" to "Music",
        "Movies" to "Movies",
        "DCIM" to "DCIM",
    )

    fun existing(rootPath: String): List<StorageShortcut> = definitions.mapNotNull { (label, folder) ->
        val file = File(rootPath, folder)
        if (file.isDirectory) StorageShortcut(label, file.path) else null
    }
}
