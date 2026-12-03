package com.crowleysimon.files.testing

import com.crowleysimon.files.data.MediaStoreRecentSource
import com.crowleysimon.files.data.RecentMediaFile

class FakeMediaStoreRecentSource(
    var recentFiles: List<RecentMediaFile> = emptyList(),
    var searchFiles: List<RecentMediaFile> = emptyList(),
) : MediaStoreRecentSource {
    var recentLimit: Int? = null
        private set

    override suspend fun recent(limit: Int): List<RecentMediaFile> {
        recentLimit = limit
        return recentFiles.take(limit)
    }

    override suspend fun search(query: String, limit: Int): List<RecentMediaFile> =
        searchFiles.filter { it.name.contains(query, ignoreCase = true) }.take(limit)
}
