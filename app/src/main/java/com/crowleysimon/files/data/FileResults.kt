package com.crowleysimon.files.data

import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.RecentFile

sealed interface ListingError {
    data object NotDirectory : ListingError
    data object Unreadable : ListingError
    data object Unavailable : ListingError
}

data class ListingResult(
    val entries: List<FileEntry> = emptyList(),
    val error: ListingError? = null,
)

data class SearchResult(
    val items: List<FileEntry> = emptyList(),
    val truncated: Boolean = false,
    val error: ListingError? = null,
)

class ListingException(val reason: ListingError, cause: Throwable? = null) : java.io.IOException(
    when (reason) {
        ListingError.NotDirectory -> "Not a directory"
        ListingError.Unreadable -> "Directory is unreadable"
        ListingError.Unavailable -> "Storage or MediaStore is unavailable"
    }, cause,
)
