package com.crowleysimon.files.data

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.crowleysimon.files.di.DatabaseModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        FilesDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun versionOneRecentsSurviveRealVersionTwoAndThreeMigrations() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(TEST_DATABASE)
        // Start from the actual version-one table, independent of generated
        // current schemas, then exercise both sequentially registered migrations.
        context.openOrCreateDatabase(TEST_DATABASE, Context.MODE_PRIVATE, null).use { database ->
            database.execSQL("CREATE TABLE IF NOT EXISTS `recent_opens` (`path` TEXT NOT NULL, `opened_at` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            database.execSQL("INSERT INTO recent_opens(path, opened_at) VALUES('/storage/emulated/0/photo.jpg', 12)")
            database.version = 1
        }

        // Room validates the migrated schema against the exported version-two
        // schema, in addition to checking data survived the actual migration.
        // version-two rows deliberately retain old pages while version-three
        // directory cleanup must have the new bounded inventory.
        helper.runMigrationsAndValidate(TEST_DATABASE, 3, true,
            DatabaseModule.MIGRATION_1_2, DatabaseModule.MIGRATION_2_3).apply {
            query("SELECT path, opened_at FROM recent_opens").use { recent ->
                assertTrue(recent.moveToFirst())
                assertEquals("/storage/emulated/0/photo.jpg", recent.getString(0))
                assertEquals(12L, recent.getLong(1))
            }
            val indexes = mutableSetOf<String>()
            query("PRAGMA index_list('recent_opens')").use {
                val nameColumn = it.getColumnIndexOrThrow("name")
                while (it.moveToNext()) indexes += it.getString(nameColumn)
            }
            assertTrue("index_recent_opens_opened_at" in indexes)
            for (table in listOf("file_operations", "file_operation_entries", "selection_payloads")) {
                query("SELECT * FROM $table").use { assertEquals(0, it.count) }
            }
            close()
        }
    }

    @Test
    fun versionTwoJournalSurvivesButDirectoryCleanupCannotUseItsMissingInventory() {
        helper.createDatabase(TEST_DATABASE, 2).apply {
            execSQL("INSERT INTO file_operations(id, kind, destination, createdAt, state, cancelRequested) " +
                "VALUES('legacy-delete', 'DELETE', NULL, 12, 'RUNNING', 0)")
            execSQL("INSERT INTO file_operation_entries(operation_id, ordinal, source, target, stage, directory, identity, state) " +
                "VALUES('legacy-delete', 0, '/storage/emulated/0/Download/old', NULL, NULL, 1, 'key|4096|12|false', 'SOURCE_CLEANUP')")
            close()
        }
        helper.runMigrationsAndValidate(TEST_DATABASE, 3, true, DatabaseModule.MIGRATION_2_3).apply {
            query("SELECT state, cleanupManifest FROM file_operation_entries WHERE operation_id = 'legacy-delete'").use {
                assertTrue(it.moveToFirst())
                assertEquals("SOURCE_CLEANUP", it.getString(0))
                assertTrue(it.isNull(1))
            }
            close()
        }
    }

    private companion object { const val TEST_DATABASE = "files-migration" }
}
