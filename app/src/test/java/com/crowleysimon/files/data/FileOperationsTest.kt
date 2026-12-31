package com.crowleysimon.files.data

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileOperationsTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var operations: FileOperations

    @Before
    fun setUp() {
        operations = FileOperations(Dispatchers.Unconfined, StorageRootPolicy(
            com.crowleysimon.files.testing.FakeStorageLocations(listOf(
                com.crowleysimon.files.domain.StorageRoot("test", "Test", temp.root.path, false),
            )),
        ))
    }

    @Test
    fun createDirectoryRejectsCollisionsAndBadNames() = runBlocking {
        val parent = temp.newFolder("parent")
        val made = operations.createDirectory(parent, "New folder")
        assertTrue(made is FileResult.Success)
        assertTrue(File(parent, "New folder").isDirectory)

        assertEquals(
            FileOpError.EXISTS,
            (operations.createDirectory(parent, "New folder") as FileResult.Failure).error,
        )
        assertEquals(
            FileOpError.INVALID_NAME,
            (operations.createDirectory(parent, "bad/name") as FileResult.Failure).error,
        )
    }

    @Test
    fun renameMovesTheNameAndRefusesCollisions() = runBlocking {
        val dir = temp.newFolder("rename")
        val source = File(dir, "old.txt").apply { writeText("hello") }
        File(dir, "taken.txt").writeText("keep me")

        val renamed = operations.rename(source, "new.txt")
        assertTrue(renamed is FileResult.Success)
        assertFalse(source.exists())
        assertEquals("hello", File(dir, "new.txt").readText())

        assertEquals(
            FileOpError.EXISTS,
            (operations.rename(File(dir, "new.txt"), "taken.txt") as FileResult.Failure).error,
        )
        assertEquals("keep me", File(dir, "taken.txt").readText())
        assertEquals(
            FileOpError.UNCHANGED,
            (operations.rename(File(dir, "new.txt"), "new.txt") as FileResult.Failure).error,
        )
    }

    @Test
    fun copyRecursesAndLeavesTheSource() = runBlocking {
        val source = temp.newFolder("source")
        File(source, "a.txt").writeText("a")
        File(source, "sub").mkdir()
        File(source, "sub/b.txt").writeText("b")
        val destination = temp.newFolder("destination")

        val report = operations.copy(listOf(source), destination)

        assertTrue(report.failed.isEmpty())
        assertEquals(listOf(source.path), report.succeeded)
        assertEquals("a", File(destination, "source/a.txt").readText())
        assertEquals("b", File(destination, "source/sub/b.txt").readText())
        assertTrue(source.exists())
    }

    @Test
    fun copyNeverOverwritesAndRefusesItsOwnDescendant() = runBlocking {
        val source = temp.newFolder("source")
        File(source, "a.txt").writeText("a")
        val destination = temp.newFolder("destination")
        File(destination, "source").mkdir()
        File(destination, "source/a.txt").writeText("original")

        val conflict = operations.copy(listOf(source), destination)
        assertEquals(FileOpError.EXISTS, conflict.failed.single().error)
        assertEquals("original", File(destination, "source/a.txt").readText())

        val inner = File(source, "inner").apply { mkdir() }
        val inside = operations.copy(listOf(source), inner)
        assertEquals(FileOpError.INVALID_TARGET, inside.failed.single().error)
    }

    @Test
    fun moveRenamesOrCopiesThenDeletes() = runBlocking {
        val from = temp.newFolder("from")
        val to = temp.newFolder("to")
        val file = File(from, "move.txt").apply { writeText("move me") }

        val report = operations.move(listOf(file), to)

        assertTrue(report.failed.isEmpty())
        assertFalse(file.exists())
        assertEquals("move me", File(to, "move.txt").readText())
    }

    @Test
    fun moveToSameParentIsANoOp() = runBlocking {
        val dir = temp.newFolder("same")
        val file = File(dir, "keep.txt").apply { writeText("keep") }

        val report = operations.move(listOf(file), dir)

        assertTrue(report.failed.isEmpty())
        assertTrue(file.exists())
        assertEquals("keep", file.readText())
    }

    @Test
    fun deleteRemovesTreesAndReportsMissingFiles() = runBlocking {
        val tree = temp.newFolder("tree")
        File(tree, "a.txt").writeText("a")
        File(tree, "nested").mkdir()
        File(tree, "nested/b.txt").writeText("b")

        val report = operations.delete(listOf(tree, File(tree, "missing.txt")))

        assertFalse(tree.exists())
        assertEquals(listOf(tree.path), report.succeeded)
        assertEquals(FileOpError.NOT_FOUND, report.failed.single().error)
    }

    @Test
    fun progressCoversEachTopLevelItem() = runBlocking {
        val first = temp.newFile("one.txt").apply { writeText("1") }
        val second = temp.newFile("two.txt").apply { writeText("2") }
        val destination = temp.newFolder("dest")
        val events = mutableListOf<Triple<Int, Int, String>>()

        operations.copy(listOf(first, second), destination) { done, total, current ->
            events += Triple(done, total, current)
        }

        assertEquals(listOf(Triple(0, 2, "one.txt"), Triple(1, 2, "one.txt"), Triple(2, 2, "two.txt")), events)
    }
}
