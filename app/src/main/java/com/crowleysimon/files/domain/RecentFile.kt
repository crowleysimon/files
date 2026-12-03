package com.crowleysimon.files.domain

import java.util.Locale

/** A file in the Recent tab. [openedAt] is 0 when the app has never opened it. */
data class RecentFile(
    val path: String,
    val name: String,
    val size: Long,
    val modifiedAt: Long,
    val addedAt: Long,
    val openedAt: Long,
    val mimeType: String,
) {
    val sortAt: Long get() = maxOf(modifiedAt, openedAt)

    val parentPath: String?
        get() = path.substringBeforeLast('/', "").ifEmpty { null }

    val extension: String
        get() = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
}

enum class RecentPeriod {
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    EARLIER,
}

data class RecentGroup(
    val period: RecentPeriod,
    val files: List<RecentFile>,
)
