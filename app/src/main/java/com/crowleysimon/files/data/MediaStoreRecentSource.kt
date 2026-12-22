package com.crowleysimon.files.data

import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import com.crowleysimon.files.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

data class RecentMediaFile(
    val path: String,
    val name: String,
    val size: Long,
    val modifiedAt: Long,
    val addedAt: Long,
    val mimeType: String,
)

interface MediaStoreRecentSource {
    suspend fun recent(limit: Int): List<RecentMediaFile>
    suspend fun search(query: String, limit: Int): List<RecentMediaFile>
}

@Singleton
class AndroidMediaStoreRecentSource @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) : MediaStoreRecentSource {
    private val visibleSelection: String
        get() = "${MediaStore.MediaColumns.IS_PENDING} = 0 AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"

    override suspend fun recent(limit: Int): List<RecentMediaFile> = withContext(io) {
        query(
            selection = visibleSelection,
            selectionArgs = null,
            limit = limit,
        )
    }

    override suspend fun search(query: String, limit: Int): List<RecentMediaFile> = withContext(io) {
        query(
            selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\' AND $visibleSelection",
            selectionArgs = arrayOf(likePattern(query)),
            limit = limit,
        )
    }

    @Suppress("DEPRECATION")
    private fun query(
        selection: String?,
        selectionArgs: Array<String>?,
        limit: Int,
    ): List<RecentMediaFile> {
        if (limit <= 0) return emptyList()
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.MIME_TYPE,
        )
        val args = Bundle().apply {
            if (selection != null) putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            if (selectionArgs != null) putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putString(
                ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }
        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        return try {
            context.contentResolver.query(uri, projection, args, null)?.use { cursor ->
                val pathIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val modifiedIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val addedIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val mimeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                buildList {
                    while (cursor.moveToNext()) {
                        val path = cursor.getString(pathIndex) ?: continue
                        val name = cursor.getString(nameIndex) ?: continue
                        val modified = cursor.getLong(modifiedIndex) * 1000L
                        val added = cursor.getLong(addedIndex) * 1000L
                        add(
                            RecentMediaFile(
                                path = path,
                                name = name,
                                size = cursor.getLong(sizeIndex),
                                modifiedAt = if (modified > 0) modified else added,
                                addedAt = if (added > 0) added else modified,
                                mimeType = cursor.getString(mimeIndex).orEmpty(),
                            ),
                        )
                    }
                }
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun likePattern(query: String): String = buildString {
        append('%')
        query.forEach { char ->
            if (char == '\\' || char == '%' || char == '_') append('\\')
            append(char)
        }
        append('%')
    }
}
