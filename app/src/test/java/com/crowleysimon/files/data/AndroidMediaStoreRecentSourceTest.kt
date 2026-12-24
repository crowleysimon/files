package com.crowleysimon.files.data

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidMediaStoreRecentSourceTest {
    private lateinit var db: SQLiteDatabase

    @Before
    fun setUp() {
        db = SQLiteDatabase.create(null)
        db.execSQL(
            """
            CREATE TABLE files (
                _data TEXT,
                _display_name TEXT,
                _size INTEGER,
                date_modified INTEGER,
                date_added INTEGER,
                mime_type TEXT,
                is_pending INTEGER,
                is_trashed INTEGER
            )
            """.trimIndent(),
        )
        insert("/storage/100% real.txt", "100% real.txt")
        insert("/storage/1000 files.txt", "1000 files.txt")
        insert("/storage/a_b.txt", "a_b.txt")
        insert("/storage/axb.txt", "axb.txt")
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, FakeMediaProvider(db))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun searchTreatsLikeWildcardsInQueryLiterally() = runBlocking {
        val source = AndroidMediaStoreRecentSource(
            StorageRootPolicy(com.crowleysimon.files.testing.FakeStorageLocations(
                listOf(com.crowleysimon.files.domain.StorageRoot("test", "Test", "/storage", false)),
            )),
            ApplicationProvider.getApplicationContext<Context>(),
            Dispatchers.Unconfined,
        )

        assertEquals(listOf("100% real.txt"), source.search("100%", 20).map { it.name })
        assertEquals(listOf("a_b.txt"), source.search("a_b", 20).map { it.name })
    }

    private fun insert(path: String, name: String) {
        db.execSQL(
            "INSERT INTO files VALUES (?, ?, 1, 100, 100, 'text/plain', 0, 0)",
            arrayOf<Any?>(path, name),
        )
    }

    private class FakeMediaProvider(private val db: SQLiteDatabase) : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            queryArgs: Bundle?,
            cancellationSignal: CancellationSignal?,
        ): Cursor = queryInternal(
            projection = projection,
            selection = queryArgs?.getString(ContentResolver.QUERY_ARG_SQL_SELECTION),
            selectionArgs = queryArgs?.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS),
            sortOrder = queryArgs?.getString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER),
            limit = queryArgs?.getInt(ContentResolver.QUERY_ARG_LIMIT, -1) ?: -1,
        )

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor = queryInternal(projection, selection, selectionArgs, sortOrder, -1)

        private fun queryInternal(
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
            limit: Int,
        ): Cursor {
            val sql = buildString {
                append("SELECT ")
                append(projection?.joinToString(", ") ?: "*")
                append(" FROM files")
                if (!selection.isNullOrBlank()) append(" WHERE $selection")
                if (!sortOrder.isNullOrBlank()) append(" ORDER BY $sortOrder")
                if (limit > 0) append(" LIMIT $limit")
            }
            return db.rawQuery(sql, selectionArgs)
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }
}
