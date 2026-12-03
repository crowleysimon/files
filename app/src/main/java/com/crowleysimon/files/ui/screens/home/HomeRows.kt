package com.crowleysimon.files.ui.screens.home

import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.RecentFile

sealed interface HomeRow {
    val key: String

    data class Header(val title: String, val id: String = title) : HomeRow {
        override val key: String get() = "header:$id"
    }

    data class Recent(val file: RecentFile) : HomeRow {
        override val key: String get() = "recent:${file.path}"
    }

    data class Location(
        val label: String,
        val path: String,
        val detail: String,
        val removable: Boolean = false,
    ) : HomeRow {
        override val key: String get() = "location:$path"
    }

    data class File(val entry: FileEntry) : HomeRow {
        override val key: String get() = "file:${entry.path}"
    }

    data class Empty(val title: String, val hint: String) : HomeRow {
        override val key: String get() = "empty:$title"
    }
}

fun HomeRow.isSelectable(): Boolean =
    this is HomeRow.Recent || this is HomeRow.Location || this is HomeRow.File

fun List<HomeRow>.selectableIndexes(): List<Int> =
    indices.filter { this[it].isSelectable() }

/** The 1-based number shortcut's target row, ignoring section headers. */
fun List<HomeRow>.nthSelectableIndex(number: Int): Int? =
    selectableIndexes().getOrNull(number - 1)

fun List<HomeRow>.pathFor(row: HomeRow): String? = when (row) {
    is HomeRow.Recent -> row.file.path
    is HomeRow.Location -> row.path
    is HomeRow.File -> row.entry.path
    else -> null
}
