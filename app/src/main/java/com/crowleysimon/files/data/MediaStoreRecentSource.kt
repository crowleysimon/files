package com.crowleysimon.files.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import com.crowleysimon.files.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

data class RecentMediaFile(val path: String, val name: String, val size: Long, val modifiedAt: Long, val addedAt: Long, val mimeType: String)
data class MediaPage(val items: List<RecentMediaFile>, val atLimit: Boolean)

interface MediaStoreRecentSource {
    suspend fun recent(limit: Int): List<RecentMediaFile> = recentPage(limit).items
    suspend fun search(query: String, limit: Int): List<RecentMediaFile> = searchPage(query, limit).items
    suspend fun recentPage(limit: Int): MediaPage = MediaPage(recent(limit), false)
    suspend fun searchPage(query: String, limit: Int): MediaPage = MediaPage(search(query, limit), false)
}

@Singleton
class AndroidMediaStoreRecentSource @Inject constructor(
    private val rootPolicy: StorageRootPolicy,
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) : MediaStoreRecentSource {
    private val visibleSelection get() = "${MediaStore.MediaColumns.IS_PENDING} = 0 AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"

    override suspend fun recentPage(limit: Int): MediaPage = withContext(io) {
        query(visibleSelection, null, limit)
    }

    override suspend fun searchPage(query: String, limit: Int): MediaPage = withContext(io) {
        query("${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\' AND $visibleSelection", arrayOf(likePattern(query)), limit)
    }

    @Suppress("DEPRECATION")
    private fun query(selection: String?, selectionArgs: Array<String>?, limit: Int): MediaPage {
        if (limit <= 0) return MediaPage(emptyList(), false)
        val projection = arrayOf(MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.MIME_TYPE)
        val args = Bundle().apply {
            if (selection != null) putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            if (selectionArgs != null) putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${MediaStore.MediaColumns.DATE_MODIFIED} DESC")
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }
        val roots = rootPolicy.roots()
        try {
            val cursor = context.contentResolver.query(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), projection, args, null)
                ?: throw ListingException(ListingError.Unavailable)
            return cursor.use {
                val pathIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                val nameIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val modifiedIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val addedIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val mimeIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val result = mutableListOf<RecentMediaFile>()
                while (it.moveToNext()) {
                    val path = it.getString(pathIndex) ?: continue
                    val file = File(path).canonicalFile
                    if (roots.none { root -> file.toPath().startsWith(root.toPath()) }) continue
                    if (file.isDirectory) continue
                    val name = it.getString(nameIndex) ?: continue
                    val modified = it.getLong(modifiedIndex) * 1000L
                    val added = it.getLong(addedIndex) * 1000L
                    result += RecentMediaFile(path, name, it.getLong(sizeIndex),
                        if (modified > 0) modified else added,
                        if (added > 0) added else modified, it.getString(mimeIndex).orEmpty())
                }
                MediaPage(result, result.size >= limit)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: ListingException) {
            throw failure
        } catch (failure: Exception) {
            throw ListingException(ListingError.Unavailable, failure)
        }
    }

    private fun likePattern(query: String) = buildString {
        append('%')
        query.forEach { char ->
            if (char == '\\' || char == '%' || char == '_') append('\\')
            append(char)
        }
        append('%')
    }
}
