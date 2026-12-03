package com.crowleysimon.files.domain

import java.util.Locale

enum class SortMode {
    NAME,
    DATE,
    SIZE,
    TYPE;

    fun next(): SortMode = when (this) {
        NAME -> DATE
        DATE -> SIZE
        SIZE -> TYPE
        TYPE -> NAME
    }

    fun previous(): SortMode = when (this) {
        NAME -> TYPE
        TYPE -> SIZE
        SIZE -> DATE
        DATE -> NAME
    }
}

object FileSort {
    fun entries(
        entries: List<FileEntry>,
        mode: SortMode,
        ascending: Boolean,
        showHidden: Boolean,
    ): List<FileEntry> {
        val visible = entries.filter { showHidden || !it.isHidden }
        val (directories, files) = visible.partition(FileEntry::isDirectory)
        val comparator = comparator(mode)
        val ordered = if (ascending) comparator else comparator.reversed()
        return directories.sortedWith(ordered) + files.sortedWith(ordered)
    }

    private fun comparator(mode: SortMode): Comparator<FileEntry> = Comparator { a, b ->
        val primary = when (mode) {
            SortMode.NAME -> 0
            SortMode.DATE -> a.modifiedAt.compareTo(b.modifiedAt)
            SortMode.SIZE -> a.size.compareTo(b.size)
            SortMode.TYPE -> a.extension.compareTo(b.extension, ignoreCase = true)
        }
        if (primary != 0) primary else naturalCompare(a.name, b.name)
    }

    /** Case-insensitive, number-aware ordering: a2 before a10. */
    fun naturalCompare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                val startA = i
                val startB = j
                while (i < a.length && a[i].isDigit()) i++
                while (j < b.length && b[j].isDigit()) j++
                val numberA = a.substring(startA, i).trimStart('0').ifEmpty { "0" }
                val numberB = b.substring(startB, j).trimStart('0').ifEmpty { "0" }
                if (numberA.length != numberB.length) return numberA.length - numberB.length
                val numeric = numberA.compareTo(numberB)
                if (numeric != 0) return numeric
            } else {
                val lowerA = ca.lowercase(Locale.ROOT)
                val lowerB = cb.lowercase(Locale.ROOT)
                val lexical = lowerA.compareTo(lowerB)
                if (lexical != 0) return lexical
                i++
                j++
            }
        }
        return (a.length - i).compareTo(b.length - j)
    }
}
