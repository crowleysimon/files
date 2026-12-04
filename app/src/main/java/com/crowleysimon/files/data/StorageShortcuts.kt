package com.crowleysimon.files.data

import androidx.annotation.StringRes
import com.crowleysimon.files.R
import com.crowleysimon.files.domain.StorageShortcut
import java.io.File

/** Built-in locations that make the two promoted jobs one keypress away. */
object StorageShortcuts {
    private val definitions = listOf(
        R.string.shortcut_downloads to "Download",
        R.string.shortcut_documents to "Documents",
        R.string.shortcut_pictures to "Pictures",
        R.string.shortcut_music to "Music",
        R.string.shortcut_movies to "Movies",
        R.string.shortcut_dcim to "DCIM",
    )

    fun existing(rootPath: String, resolve: (@StringRes Int) -> String): List<StorageShortcut> =
        definitions.mapNotNull { (labelRes, folder) ->
            val file = File(rootPath, folder)
            if (file.isDirectory) StorageShortcut(resolve(labelRes), file.path) else null
        }
}
