package com.crowleysimon.files.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecentOpenDaoTest {
    private lateinit var database: FilesDatabase
    private lateinit var dao: RecentOpenDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            FilesDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = database.recentOpenDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun upsertReplacesAndOrdersNewestFirst() = runTest {
        dao.upsert(RecentOpenEntity("/a", 10))
        dao.upsert(RecentOpenEntity("/b", 20))
        dao.upsert(RecentOpenEntity("/a", 30))

        assertEquals(listOf("/a", "/b"), dao.all().map { it.path })
        assertEquals(30, dao.all().first { it.path == "/a" }.openedAt)
        assertEquals(listOf("/a", "/b"), dao.allFlow().first().map { it.path })
    }

    @Test
    fun renameAndMoveUnderRewritePaths() = runTest {
        dao.upsert(RecentOpenEntity("/root/a.txt", 10))
        dao.upsert(RecentOpenEntity("/root/folder/b.txt", 20))
        dao.upsert(RecentOpenEntity("/root/folder-other/c.txt", 30))

        dao.rename("/root/a.txt", "/root/renamed.txt")
        dao.moveUnder("/root/folder", "/root/moved")

        assertEquals(
            listOf("/root/folder-other/c.txt", "/root/moved/b.txt", "/root/renamed.txt"),
            dao.all().map { it.path },
        )
    }

    @Test
    fun deleteUnderDoesNotTouchSiblingsWithTheSamePrefix() = runTest {
        dao.upsert(RecentOpenEntity("/root/folder/a.txt", 10))
        dao.upsert(RecentOpenEntity("/root/folder/sub/b.txt", 20))
        dao.upsert(RecentOpenEntity("/root/folder-other/c.txt", 30))

        dao.deleteUnder("/root/folder")

        assertEquals(listOf("/root/folder-other/c.txt"), dao.all().map { it.path })
    }

    @Test
    fun clearRemovesEverything() = runTest {
        dao.upsert(RecentOpenEntity("/a", 10))
        dao.clear()
        assertEquals(emptyList<RecentOpenEntity>(), dao.all())
    }
}
