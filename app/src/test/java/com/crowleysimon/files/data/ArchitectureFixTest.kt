package com.crowleysimon.files.data

import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.testing.FakeMediaStoreRecentSource
import com.crowleysimon.files.testing.FakeRecentOpenDao
import com.crowleysimon.files.testing.FakeSettingsStore
import com.crowleysimon.files.testing.FakeStorageLocations
import com.crowleysimon.files.ui.nav.Screen
import com.crowleysimon.files.ui.nav.saveKey
import com.crowleysimon.files.ui.nav.withDurableSelection
import com.crowleysimon.files.ui.screens.home.HomeTab
import com.crowleysimon.files.ui.screens.home.HomeViewModel
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes
import java.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ArchitectureFixTest {
    @get:Rule val temp = TemporaryFolder()
    private val clock = Clock.systemUTC()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun unavailableRootsFailClosedAndExactRootsCannotBeDamaged() = runTest {
        val root = temp.newFolder("approved")
        val file = File(root, "file").apply { writeText("keep") }
        val locations = FakeStorageLocations(listOf(StorageRoot("r", "Root", root.path, false)))
        val operations = FileOperations(Dispatchers.Unconfined, StorageRootPolicy(locations))
        assertEquals(FileOpError.OUTSIDE_ROOT,
            operations.delete(listOf(root)).failed.single().error)
        locations.roots = emptyList()
        assertEquals(FileOpError.ROOT_UNAVAILABLE,
            operations.delete(listOf(file)).failed.single().error)
        assertTrue(file.isFile)
        assertEquals(FileOpError.ROOT_UNAVAILABLE,
            (operations.rename(file, "new") as FileResult.Failure).error)
    }

    @Test fun committedMoveIsRecoveredFromJournalPhase() = runTest {
        val root = temp.newFolder("committed")
        val source = File(root, "source").apply { writeText("old") }
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        val identity = captureIdentity(source).encoded
        source.copyTo(target, overwrite = false)
        target.setLastModified(source.lastModified())
        source.delete()
        val database = database()
        val id = insert(database, OperationEntryEntity("id", 0, source.path, target.path, null,
            false, identity, EntryStatus.COMMITTING, committedIdentity = captureIdentity(target).encoded), destination, "MOVE")
        coordinator(database, root).start(id)
        advanceUntilIdle()
        val read = database.operationDao().read(id)!!
        assertEquals(OperationStatus.DONE, read.operation.state)
        assertEquals(EntryStatus.SUCCEEDED, read.entries.single().state)
        assertEquals("old", target.readText())
        database.close()
    }

    @Test fun committedMoveWithSourceStillPresentFinishesSourceCleanup() = runTest {
        val root = temp.newFolder("commit-before-source-cleanup")
        val source = File(root, "source").apply { writeText("committed") }
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        source.copyTo(target)
        target.setLastModified(source.lastModified())
        val database = database()
        val id = insert(database, OperationEntryEntity("id", 0, source.path, target.path, null,
            false, captureIdentity(source).encoded, EntryStatus.COMMITTING,
            committedIdentity = captureIdentity(target).encoded), destination, "MOVE")
        coordinator(database, root).start(id)
        advanceUntilIdle()
        assertEquals(EntryStatus.SUCCEEDED, database.operationDao().entries(id).single().state)
        assertFalse(source.exists())
        assertEquals("committed", target.readText())
        database.close()
    }

    @Test fun changedSourceIsPartialAndIsNotDeleted() = runTest {
        val root = temp.newFolder("changed")
        val source = File(root, "source").apply { writeText("old") }
        val identity = captureIdentity(source).encoded
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        source.copyTo(target, overwrite = false)
        target.setLastModified(source.lastModified())
        source.writeText("newer content")
        val database = database()
        val id = insert(database, OperationEntryEntity("id", 0, source.path, target.path, null,
            false, identity, EntryStatus.TARGET_COMMITTED, committedIdentity = captureIdentity(target).encoded), destination, "MOVE")
        coordinator(database, root).start(id)
        advanceUntilIdle()
        assertEquals(EntryStatus.PARTIAL, database.operationDao().entries(id).single().state)
        assertEquals("newer content", source.readText())
        assertEquals("old", target.readText())
        database.close()
    }

    @Test fun stagedRestartDiscoversLaterTargetWithoutOverwritingIt() = runTest {
        val root = temp.newFolder("conflict")
        val source = File(root, "source").apply { writeText("source") }
        val identity = captureIdentity(source).encoded
        val destination = File(root, "destination").apply { mkdir() }
        val stageRoot = OperationCoordinator.stageRoot(destination, "id")
        val stage = File(stageRoot, "0").apply { parentFile.mkdirs(); writeText("source") }
        File(stageRoot, ".operation-owner").writeText("id")
        val target = File(destination, source.name).apply { writeText("later target") }
        val database = database()
        val id = insert(database, OperationEntryEntity(operationId = "id", ordinal = 0, source = source.path,
            target = target.path, stage = stage.path, directory = false, identity = identity,
            state = EntryStatus.STAGED), destination)
        coordinator(database, root).start(id)
        advanceUntilIdle()
        assertEquals(FileOpError.EXISTS, FileOpError.valueOf(database.operationDao().entries(id).single().error!!))
        assertEquals("later target", target.readText())
        assertEquals("source", source.readText())
        database.close()
    }

    @Test fun cancellationWaitsForCommittedEntrySettlement() = runTest {
        val root = temp.newFolder("cancel")
        val source = File(root, "source").apply { writeText("source") }
        val destination = File(root, "destination").apply { mkdir() }
        val database = database()
        val id = insert(database, OperationEntryEntity("id", 0, source.path,
            File(destination, source.name).path,
            File(OperationCoordinator.stageRoot(destination, "id"), "0").path,
            false, captureIdentity(source).encoded, EntryStatus.STAGED), destination)
        val files = FileOperations(Dispatchers.Unconfined, StorageRootPolicy(locations(root)))
        File(OperationCoordinator.stageRoot(destination, "id"), "0").apply { parentFile.mkdirs(); writeText("source") }
        File(OperationCoordinator.stageRoot(destination, "id"), ".operation-owner").writeText("id")
        val pendingRecovery = CoroutineScope(kotlinx.coroutines.test.StandardTestDispatcher(testScheduler))
        val recents = RecentOpensRepository(FakeRecentOpenDao(), clock, CoroutineScope(Dispatchers.Unconfined))
        OperationCoordinator(database.operationDao(), files, StorageRootPolicy(locations(root)), recents, pendingRecovery).cancel(id)
        assertEquals(OperationStatus.CANCELLING, database.operationDao().operation(id)!!.state)
        coordinator(database, root, files).start(id)
        advanceUntilIdle()
        val settled = database.operationDao().read(id)!!
        assertEquals(OperationStatus.CANCELLED, settled.operation.state)
        assertTrue(OperationCoordinator.report(settled).cancelled)
        assertEquals(listOf(source.path), OperationCoordinator.report(settled).succeeded)
        database.close()
    }

    @Test fun cancellationRacingTargetCommitDoesNotLoseTheCommittedOutcome() = runTest {
        val root = temp.newFolder("commit-cancel-race")
        val source = File(root, "source").apply { writeText("preserve") }
        val destination = File(root, "destination").apply { mkdir() }
        val id = "commit-race"
        val stage = File(OperationCoordinator.stageRoot(destination, id), "0").apply {
            parentFile.mkdirs()
            writeText("preserve")
        }
        File(stage.parentFile, ".operation-owner").writeText(id)
        val db = database()
        insert(db, OperationEntryEntity(id, 0, source.path, File(destination, source.name).path,
            stage.path, false, captureIdentity(source).encoded, EntryStatus.STAGED), destination, "MOVE")
        val policy = StorageRootPolicy(locations(root))
        lateinit var coordinator: OperationCoordinator
        val files = FileOperations(Dispatchers.Unconfined, policy, afterCommit = { coordinator.cancel(id) })
        coordinator = coordinator(db, root, files)
        try {
            coordinator.start(id)
            advanceUntilIdle()

            val settled = db.operationDao().read(id)!!
            assertEquals(OperationStatus.CANCELLED, settled.operation.state)
            assertEquals(EntryStatus.SUCCEEDED, settled.entries.single().state)
            assertEquals("preserve", File(destination, source.name).readText())
            assertFalse(source.exists())
        } finally {
            db.close()
        }
    }

    @Test fun committedTargetSurvivesCancellationAndCheckpointRecovery() = runTest {
        val root = temp.newFolder("committing-cancelled")
        val source = File(root, "source").apply { writeText("committed") }
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        source.copyTo(target)
        target.setLastModified(source.lastModified())
        val stageRoot = OperationCoordinator.stageRoot(destination, "id").apply { mkdirs() }
        File(stageRoot, ".operation-owner").writeText("id")
        val db = database()
        try {
            val id = insert(db, OperationEntryEntity("id", 0, source.path, target.path,
                File(stageRoot, "0").path, false, captureIdentity(source).encoded, EntryStatus.COMMITTING,
                committedIdentity = captureIdentity(target).encoded), destination, "MOVE")
            db.operationDao().requestCancel(id)
            val recovered = coordinator(db, root)

            // The target rename committed, but its TARGET_COMMITTED checkpoint did
            // not. A persisted cancellation must not roll the visible commit back.
            recovered.start(id)
            advanceUntilIdle()
            val settled = db.operationDao().read(id)!!
            assertEquals(OperationStatus.CANCELLED, settled.operation.state)
            assertEquals(EntryStatus.SUCCEEDED, settled.entries.single().state)
            assertEquals("committed", target.readText())
            assertFalse(source.exists())
            assertFalse(stageRoot.exists())

            // Terminal replay is harmless and leaves the recovered cancellation
            // request cleared after the first process finally block.
            recovered.start(id)
            advanceUntilIdle()
            assertEquals(settled, db.operationDao().read(id))
            assertEquals("committed", target.readText())
        } finally {
            db.close()
        }
    }

    @Test fun committingDirectoryWithPostCommitChildIsPartialAndPreservesBothCopies() = runTest {
        val root = temp.newFolder("committing-directory-new-child")
        val source = File(root, "source").apply { mkdir() }
        val nested = File(source, "nested").apply { mkdir() }
        File(nested, "known.txt").writeText("known")
        val manifest = CleanupManifest.capture(source)!!
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        source.copyRecursively(target)
        target.setLastModified(source.lastModified())
        val db = database()
        try {
            insert(db, OperationEntryEntity("id", 0, source.path, target.path, null,
                true, captureIdentity(source).encoded, EntryStatus.COMMITTING, cleanupManifest = manifest,
                committedIdentity = captureIdentity(target).encoded), destination, "MOVE")
            val later = File(nested, "new.txt").apply { writeText("created after commit") }

            coordinator(db, root).start("id")
            advanceUntilIdle()

            val settled = db.operationDao().read("id")!!
            assertEquals(EntryStatus.PARTIAL, settled.entries.single().state)
            assertEquals("created after commit", later.readText())
            assertEquals("known", File(nested, "known.txt").readText())
            assertEquals("known", File(target, "nested/known.txt").readText())
        } finally {
            db.close()
        }
    }

    @Test fun checkpointFailureAfterCommitSettlesTargetInsteadOfRollingItBack() = runTest {
        val root = temp.newFolder("failed-commit-checkpoint")
        val source = File(root, "source").apply { writeText("committed") }
        val destination = File(root, "destination").apply { mkdir() }
        val db = database()
        val delegate = db.operationDao()
        var failCheckpoint = true
        val dao = object : OperationDao by delegate {
            override suspend fun updateEntry(id: String, ordinal: Int, state: String, error: String?) {
                delegate.updateEntry(id, ordinal, state, error)
                if (state == EntryStatus.TARGET_COMMITTED && failCheckpoint) {
                    failCheckpoint = false
                    throw java.io.IOException("Durable checkpoint acknowledgment failed")
                }
            }
        }
        val id = insert(db, OperationEntryEntity("id", 0, source.path,
            File(destination, source.name).path, File(OperationCoordinator.stageRoot(destination, "id"), "0").path,
            false, captureIdentity(source).encoded, EntryStatus.STAGED), destination, "MOVE")
        val stage = File(OperationCoordinator.stageRoot(destination, "id"), "0").apply {
            parentFile.mkdirs()
            writeText("committed")
        }
        File(stage.parentFile, ".operation-owner").writeText(id)
        val coordinator = OperationCoordinator(dao, FileOperations(Dispatchers.Unconfined, StorageRootPolicy(locations(root))),
            StorageRootPolicy(locations(root)), RecentOpensRepository(FakeRecentOpenDao(), clock,
                CoroutineScope(Dispatchers.Unconfined)), CoroutineScope(Dispatchers.Unconfined))
        try {
            coordinator.start(id)
            advanceUntilIdle()

            val settled = db.operationDao().read(id)!!
            assertEquals(EntryStatus.SUCCEEDED, settled.entries.single().state)
            assertEquals("committed", File(destination, source.name).readText())
            assertFalse(source.exists())
            assertFalse(OperationCoordinator.stageRoot(destination, id).exists())
        } finally {
            db.close()
        }
    }

    @Test fun committedTargetOnAnotherApprovedVolumeCannotAuthorizeSourceDeletion() = runTest {
        val sourceRoot = temp.newFolder("identity-source-root")
        val otherRoot = temp.newFolder("identity-other-root")
        val source = File(sourceRoot, "source").apply { writeText("preserve") }
        val destination = File(sourceRoot, "expected-destination").apply { mkdir() }
        val wrongTarget = File(otherRoot, source.name)
        source.copyTo(wrongTarget)
        wrongTarget.setLastModified(source.lastModified())
        val locations = FakeStorageLocations(listOf(
            StorageRoot("one", "One", sourceRoot.path, false),
            StorageRoot("two", "Two", otherRoot.path, false),
        ))
        val db = database()
        val policy = StorageRootPolicy(locations)
        val coordinator = OperationCoordinator(db.operationDao(), FileOperations(Dispatchers.Unconfined, policy),
            policy, RecentOpensRepository(FakeRecentOpenDao(), clock, CoroutineScope(Dispatchers.Unconfined)),
            CoroutineScope(Dispatchers.Unconfined))
        try {
            insert(db, OperationEntryEntity("wrong-volume", 0, source.path, wrongTarget.path, null,
                false, captureIdentity(source).encoded, EntryStatus.SOURCE_CLEANUP,
                committedIdentity = captureIdentity(wrongTarget).encoded), destination, "MOVE")
            coordinator.start("wrong-volume")
            advanceUntilIdle()

            assertEquals(EntryStatus.PARTIAL, db.operationDao().entries("wrong-volume").single().state)
            assertEquals("preserve", source.readText())
            assertEquals("preserve", wrongTarget.readText())

            val correctTarget = File(destination, source.name)
            source.copyTo(correctTarget)
            correctTarget.setLastModified(source.lastModified())
            insert(db, OperationEntryEntity("correct-volume", 0, source.path, correctTarget.path, null,
                false, captureIdentity(source).encoded, EntryStatus.SOURCE_CLEANUP,
                committedIdentity = captureIdentity(correctTarget).encoded), destination, "MOVE")
            coordinator.start("correct-volume")
            advanceUntilIdle()

            assertEquals(EntryStatus.SUCCEEDED, db.operationDao().entries("correct-volume").single().state)
            assertFalse(source.exists())
            assertEquals("preserve", correctTarget.readText())
        } finally {
            db.close()
        }
    }

    @Test fun nullIdentityKeyMakesCommittedMovePartialWithoutDeletingSource() = runTest {
        val root = temp.newFolder("null-identity-key")
        val source = File(root, "source").apply { writeText("preserve") }
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        source.copyTo(target)
        target.setLastModified(source.lastModified())
        val db = database()
        val policy = StorageRootPolicy(locations(root))
        val coordinator = OperationCoordinator(db.operationDao(), FileOperations(Dispatchers.Unconfined, policy),
            policy, RecentOpensRepository(FakeRecentOpenDao(), clock, CoroutineScope(Dispatchers.Unconfined)),
            CoroutineScope(Dispatchers.Unconfined), readIdentity = { file, directory ->
                identityFromAttributes(attributesWithoutKey(file), directory)
            })
        try {
            assertThrows(java.io.IOException::class.java) {
                identityFromAttributes(attributesWithoutKey(source), expectedDirectory = false)
            }
            insert(db, OperationEntryEntity("id", 0, source.path, target.path, null,
                false, captureIdentity(source).encoded, EntryStatus.SOURCE_CLEANUP,
                committedIdentity = captureIdentity(target).encoded), destination, "MOVE")
            coordinator.start("id")
            advanceUntilIdle()

            assertEquals(EntryStatus.PARTIAL, db.operationDao().entries("id").single().state)
            assertEquals("preserve", source.readText())
            assertEquals("preserve", target.readText())
        } finally {
            db.close()
        }
    }

    @Test fun identityAttributeReadFailureMakesCommittedMovePartialWithoutDeletingSource() = runTest {
        val root = temp.newFolder("identity-attribute-failure")
        val source = File(root, "source").apply { writeText("preserve") }
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        source.copyTo(target)
        target.setLastModified(source.lastModified())
        val db = database()
        val policy = StorageRootPolicy(locations(root))
        val coordinator = OperationCoordinator(db.operationDao(), FileOperations(Dispatchers.Unconfined, policy),
            policy, RecentOpensRepository(FakeRecentOpenDao(), clock, CoroutineScope(Dispatchers.Unconfined)),
            CoroutineScope(Dispatchers.Unconfined), readIdentity = { file, directory ->
                if (file.canonicalFile == source.canonicalFile) {
                    throw java.io.IOException("Simulated attribute read failure")
                }
                captureIdentity(file, directory)
            })
        try {
            assertThrows(java.io.IOException::class.java) { captureIdentity(File(root, "unreadable")) }
            insert(db, OperationEntryEntity("id", 0, source.path, target.path, null,
                false, captureIdentity(source).encoded, EntryStatus.SOURCE_CLEANUP,
                committedIdentity = captureIdentity(target).encoded), destination, "MOVE")
            coordinator.start("id")
            advanceUntilIdle()

            assertEquals(EntryStatus.PARTIAL, db.operationDao().entries("id").single().state)
            assertEquals("preserve", source.readText())
            assertEquals("preserve", target.readText())
        } finally {
            db.close()
        }
    }

    @Test fun traversalReportsDepthAndEntryBoundsAndCancellation() = runTest {
        val root = temp.newFolder("search")
        var nested = root
        repeat(9) { nested = File(nested, "nested-$it").apply { mkdir() } }
        File(nested, "deep-match.txt").writeText("x")
        val bounded = Traversal.search(root, "match", 20, 400, 6, true, approve = { it })
        assertTrue(bounded.truncated)
        assertTrue(bounded.files.isEmpty())
        repeat(5) { File(root, "match-$it").writeText("x") }
        assertTrue(Traversal.search(root, "match", 20, 1, 8, true, approve = { it }).truncated)
        assertThrows(SearchCancelledException::class.java) {
            kotlinx.coroutines.runBlocking {
                Traversal.search(root, "match", 20, 100, 8, true, { it }, { true })
            }
        }
    }

    @Test fun lateHomeResponseCannotReplaceANewerFolderSnapshot() = runTest {
        val root = temp.newFolder("latest")
        val documents = File(root, "Documents").apply { mkdir() }
        File(documents, "new.txt").writeText("new")
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val media = object : MediaStoreRecentSource {
            override suspend fun recentPage(limit: Int): MediaPage {
                started.complete(Unit)
                release.await()
                return MediaPage(emptyList(), false)
            }
        }
        val repository = FileRepository(FakeStorageLocations(listOf(StorageRoot("r", "Root", root.path, false))),
            media, FakeRecentOpenDao(), clock, Dispatchers.Unconfined)
        val vm = HomeViewModel(repository, FakeSettingsStore(), clock, SavedStateHandle())
        started.await()
        vm.openFolder(documents.path)
        advanceUntilIdle()
        assertEquals(listOf("new.txt"), vm.folder.value.map { it.name })
        release.complete(Unit)
        advanceUntilIdle()
        assertEquals(HomeTab.FILES, vm.tab.value)
        assertEquals(listOf("new.txt"), vm.folder.value.map { it.name })
        assertFalse(vm.loading.value)
    }

    @Test fun tenThousandSelectionPathsAreRoomPayloadsNotSavedState() = runTest {
        val db = database()
        val selections = SelectionStore(db.selectionDao(), Dispatchers.Unconfined)
        val root = temp.newFolder("selection")
        val repo = FileRepository(locations(root), FakeMediaStoreRecentSource(), FakeRecentOpenDao(), clock, Dispatchers.Unconfined)
        val handle = SavedStateHandle()
        val vm = HomeViewModel(repo, FakeSettingsStore(), clock, handle, selections)
        val paths = List(10_000) { File(root, "file-$it").path }
        vm.selectAll(paths)
        advanceUntilIdle()
        assertEquals(10_000, vm.selection.value.size)
        assertTrue(handle.keys().none { it.contains("paths") })
        val screen = Screen.ConfirmDelete(paths).withDurableSelection(selections) as Screen.ConfirmDelete
        assertFalse(screen.saveKey().any { it == '/' })
        assertEquals(paths.toSet(), selections.read(screen.selectionId).toSet())
        val restored = HomeViewModel(repo, FakeSettingsStore(), clock, handle, selections)
        advanceUntilIdle()
        assertEquals(paths.toSet(), restored.selection.value)
        db.close()
    }

    @Test fun malformedVersionsAndRoutePayloadsAreDropped() {
        assertNull(com.crowleysimon.files.ui.nav.screenForKey("v2:edit-name:bad%%:x:1"))
        assertNull(com.crowleysimon.files.ui.nav.screenForKey("v1:operation:/root/path"))
        assertNull(com.crowleysimon.files.ui.nav.screenForKey("v2:operation:bad-id-too-long-" + "x".repeat(100)))
        assertThrows(IllegalArgumentException::class.java) { PathPayload.decode("2147483647:x") }
        assertThrows(IllegalArgumentException::class.java) { PathPayload.decode("8:short") }
    }

    @Test fun unavailableRootsDuringRecoveryArePartialAndPreserveSource() = runTest {
        val root = temp.newFolder("unavailable")
        val source = File(root, "source").writeTextAsNew("new")
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name).writeTextAsNew("old")
        source.setLastModified(target.lastModified())
        val db = database()
        val id = insert(db, OperationEntryEntity("id", 0, source.path, target.path, null, false, captureIdentity(source).encoded, EntryStatus.COMMITTING), destination, "MOVE")
        val coordinator = OperationCoordinator(db.operationDao(), FileOperations(Dispatchers.Unconfined, StorageRootPolicy(locations(root))), StorageRootPolicy(FakeStorageLocations()), RecentOpensRepository(FakeRecentOpenDao(), clock, CoroutineScope(Dispatchers.Unconfined)), CoroutineScope(Dispatchers.Unconfined))
        coordinator.start(id)
        advanceUntilIdle()
        assertTrue(db.operationDao().entries(id).single().state == EntryStatus.PARTIAL)
        assertEquals("new", source.readText())
        db.close()
    }

    @Test fun cancellationDuringStagingSettlesWithoutDeletingOrPublishingTarget() = kotlinx.coroutines.runBlocking {
        org.junit.Assume.assumeTrue(System.getProperty("os.name").contains("Linux", ignoreCase = true))
        val root = temp.newFolder("mid-staging-cancel")
        val source = File(root, "blocked-copy")
        // A FIFO makes the regular copy loop block in input.read until the test
        // explicitly opens and closes the writer: no timing sleeps or fake copier.
        assertEquals(0, ProcessBuilder("mkfifo", source.path).start().waitFor())
        // Special files are rejected by production identity capture. Preserve
        // this test's real blocking FIFO only through its isolated test seam.
        assertThrows(java.io.IOException::class.java) { captureIdentity(source) }
        val fifoIdentity = FileIdentity("blocking-fifo|${
            Files.readAttributes(source.toPath(), BasicFileAttributes::class.java).fileKey()
        }")
        val destination = File(root, "target").apply { mkdir() }
        val db = database()
        val policy = StorageRootPolicy(locations(root))
        val recents = RecentOpensRepository(FakeRecentOpenDao(), clock, CoroutineScope(Dispatchers.Unconfined))
        val worker = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Default)
        val coordinator = OperationCoordinator(db.operationDao(), FileOperations(Dispatchers.IO, policy),
            policy, recents, worker) { file, directory ->
            if (file.canonicalFile == source.canonicalFile) fifoIdentity else captureIdentity(file, directory)
        }
        try {
            val id = coordinator.create("COPY", listOf(source.path), destination.path)
            kotlinx.coroutines.withTimeout(5_000) {
                while (db.operationDao().entries(id).single().state != EntryStatus.STAGING) {
                    kotlinx.coroutines.delay(5)
                }
            }
            coordinator.cancel(id)
            assertEquals(OperationStatus.CANCELLING, db.operationDao().operation(id)!!.state)
            kotlinx.coroutines.withContext(Dispatchers.IO) { source.outputStream().use { } }
            kotlinx.coroutines.withTimeout(5_000) {
                while (db.operationDao().operation(id)?.state != OperationStatus.CANCELLED) {
                    kotlinx.coroutines.delay(5)
                }
            }
            val settled = db.operationDao().read(id)!!
            assertTrue(settled.operation.cancelRequested)
            assertEquals(EntryStatus.FAILED, settled.entries.single().state)
            assertEquals(source.path, OperationCoordinator.report(settled.entries).failed.single().path)
            assertTrue(source.isFile || source.exists())
            assertFalse(destination.listFiles().orEmpty().any { it.name == source.name })
            assertFalse(OperationCoordinator.stageRoot(destination, id).exists())
        } finally {
            worker.coroutineContext[kotlinx.coroutines.Job]?.cancel()
            db.close()
        }
    }

    @Test fun missingCommittedTargetDuringCleanupIsPartialAndCannotClaimSuccess() = runTest {
        val root = temp.newFolder("missing-committed-target")
        val original = File(root, "source").apply { writeText("preserve") }
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, original.name)
        val db = database()
        val id = insert(db, OperationEntryEntity("id", 0, original.path, target.path, null,
            false, captureIdentity(original).encoded, EntryStatus.SOURCE_CLEANUP,
            committedIdentity = captureIdentity(original).encoded), destination, "MOVE")
        original.delete()
        coordinator(db, root).start(id)
        advanceUntilIdle()
        val settled = db.operationDao().read(id)!!
        assertEquals(EntryStatus.PARTIAL, settled.entries.single().state)
        assertEquals(OperationStatus.DONE, settled.operation.state)
        assertTrue(OperationCoordinator.report(settled.entries).succeeded.isEmpty())
        db.close()
    }

    @Test fun committingWithoutTargetOrStageIsPartialAndKeepsSource() = runTest {
        val root = temp.newFolder("lost-stage")
        val source = File(root, "source").apply { writeText("keep") }
        val destination = File(root, "destination").apply { mkdir() }
        val db = database()
        val id = insert(db, OperationEntryEntity("id", 0, source.path,
            File(destination, source.name).path,
            File(OperationCoordinator.stageRoot(destination, "id"), "0").path,
            false, captureIdentity(source).encoded, EntryStatus.COMMITTING), destination, "MOVE")
        coordinator(db, root).start(id)
        advanceUntilIdle()
        assertEquals(EntryStatus.PARTIAL, db.operationDao().entries(id).single().state)
        assertEquals("keep", source.readText())
        db.close()
    }

    @Test fun unavailableScopedSearchIsAnErrorNotAnEmptyResult() = runTest {
        val root = temp.newFolder("search-unavailable")
        val locations = FakeStorageLocations(listOf(StorageRoot("r", "Root", root.path, false)))
        val repository = FileRepository(locations, FakeMediaStoreRecentSource(), FakeRecentOpenDao(),
            java.time.Clock.systemUTC(), Dispatchers.Unconfined)
        locations.roots = emptyList()
        val result = repository.search("name", root.path, emptyList(), false)
        assertEquals(ListingError.Unavailable, result.error)
        assertFalse(result.truncated)
        assertTrue(result.items.isEmpty())
    }

    @Test fun partialDeleteSettlesPerEntryAndPreservesUnfinishedContent() = runTest {
        val root = temp.newFolder("partial-delete")
        val completed = File(root, "completed").apply { writeText("removed") }
        val protected = File(root, "protected").apply { mkdir() }
        val keep = File(protected, "keep").apply { writeText("do not lose") }
        val operations = FileOperations(Dispatchers.Unconfined, StorageRootPolicy(locations(root)),
            deleteEntry = { path ->
                if (path == keep.toPath()) throw java.nio.file.AccessDeniedException(path.toString())
                Files.deleteIfExists(path)
            })
        val db = database()
        try {
            val id = coordinator(db, root, operations).create("DELETE", listOf(completed.path, protected.path), null)
            advanceUntilIdle()
            val settled = db.operationDao().read(id)!!
            val report = OperationCoordinator.report(settled.entries)

            assertEquals(OperationStatus.DONE, settled.operation.state)
            assertEquals(listOf(completed.path), report.succeeded)
            assertEquals(listOf(protected.path), report.partial.map { it.path })
            assertTrue(settled.entries.any { it.state == EntryStatus.SUCCEEDED })
            assertFalse(completed.exists())
            assertEquals("do not lose", keep.readText())
        } finally {
            db.close()
        }
    }

    @Test fun directoryRecoveryNeverDeletesANewChildOnTheOriginalStableInode() = runTest {
        val root = temp.newFolder("directory-new-child")
        val source = File(root, "source").apply { mkdir() }
        val nested = File(source, "nested").apply { mkdir() }
        File(nested, "known.txt").writeText("known")
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        val rootKey = stableDirectoryKey(source)
        assertTrue("Test requires a real stable directory fileKey", rootKey != null)
        val db = database()
        try {
            val policy = StorageRootPolicy(locations(root))
            val recents = RecentOpensRepository(FakeRecentOpenDao(), clock, CoroutineScope(Dispatchers.Unconfined))
            var committed = false
            val files = FileOperations(Dispatchers.Unconfined, policy, deleteEntry = { path ->
                if (committed && path.toFile() == File(nested, "known.txt")) {
                    // Commit is complete and this known child has been cleaned.
                    // Stop deletion without timing a real OS process kill.
                    Files.deleteIfExists(path)
                    throw EntryCancelledException()
                }
                Files.deleteIfExists(path)
            }, afterCommit = { committed = true })
            val first = OperationCoordinator(db.operationDao(), files, policy, recents,
                CoroutineScope(Dispatchers.Unconfined))
            val id = first.create("MOVE", listOf(source.path), destination.path)
            advanceUntilIdle()
            val journal = db.operationDao().read(id)!!
            assertNotNull(journal.entries.single().cleanupManifest)
            assertNotNull(journal.entries.single().committedIdentity)
            assertEquals(rootKey, stableDirectoryKey(source))
            assertEquals("known", File(target, "nested/known.txt").readText())

            // Replay the committed phase in a genuinely new coordinator.
            // The old fileKey-only test would recursively remove new.txt.
            db.operationDao().updateState(id, OperationStatus.RUNNING)
            db.operationDao().updateEntry(id, 0, EntryStatus.SOURCE_CLEANUP)
            val later = File(nested, "new.txt").apply { writeText("created after the crash") }
            val outside = File(root, "outside.txt").apply { writeText("outside is untouched") }
            coordinator(db, root).recoverAll()
            advanceUntilIdle()

            val recovered = db.operationDao().read(id)!!
            assertEquals(EntryStatus.PARTIAL, recovered.entries.single().state)
            assertEquals(OperationStatus.DONE, recovered.operation.state)
            assertEquals("created after the crash", later.readText())
            assertEquals("known", File(target, "nested/known.txt").readText())
            assertEquals("outside is untouched", outside.readText())
        } finally {
            db.close()
        }
    }

    @Test fun partiallyCleanedInventoryAllowsKnownMissingEntriesOnly() = runTest {
        val root = temp.newFolder("partly-cleaned-directory")
        val source = File(root, "source").apply { mkdir() }
        val nested = File(source, "nested").apply { mkdir() }
        val removed = File(source, "already-cleaned.txt").apply { writeText("original") }
        val remaining = File(nested, "remaining.txt").apply { writeText("original") }
        val identity = captureIdentity(source).encoded
        val manifest = CleanupManifest.capture(source)!!
        assertTrue(removed.delete())

        assertTrue(CleanupManifest.deleteVerified(source, identity, manifest) { Files.deleteIfExists(it) })
        assertFalse(source.exists())
        assertFalse(remaining.exists())
    }

    @Test fun unchangedDirectoryCleanupSucceedsWithItsCapturedInventory() = runTest {
        val root = temp.newFolder("partial-directory")
        val source = File(root, "source").apply { mkdir() }
        val nested = File(source, "nested").apply { mkdir() }
        File(nested, "known.txt").writeText("known")
        val destination = File(root, "destination").apply { mkdir() }
        val target = File(destination, source.name)
        assertTrue("Test requires a real stable directory fileKey", stableDirectoryKey(source) != null)
        val db = database()
        try {
            val id = coordinator(db, root).create("MOVE", listOf(source.path), destination.path)
            advanceUntilIdle()
            val journal = db.operationDao().read(id)!!
            assertEquals(OperationStatus.DONE, journal.operation.state)
            assertEquals(listOf(source.path), OperationCoordinator.report(journal).succeeded)
        } finally {
            db.close()
        }
        assertFalse(source.exists())
        assertEquals("known", File(target, "nested/known.txt").readText())
    }

    @Test fun inventoryWithAnUnknownSymlinkPreservesEveryEntry() = runTest {
        org.junit.Assume.assumeTrue(System.getProperty("os.name").contains("Linux", ignoreCase = true))
        val root = temp.newFolder("inventory-symlink")
        val source = File(root, "source").apply { mkdir() }
        val known = File(source, "known").apply { writeText("known") }
        val outside = File(root, "outside").apply { writeText("outside") }
        val identity = captureIdentity(source).encoded
        val manifest = CleanupManifest.capture(source)!!
        val link = File(source, "new-link")
        Files.createSymbolicLink(link.toPath(), outside.toPath())

        assertFalse(CleanupManifest.deleteVerified(source, identity, manifest) { Files.deleteIfExists(it) })
        assertEquals("known", known.readText())
        assertEquals("outside", outside.readText())
        assertTrue(Files.isSymbolicLink(link.toPath()))
    }

    @Test fun malformedNestedAndOversizedInventoriesCannotAuthorizeDeletion() = runTest {
        val root = temp.newFolder("unsafe-inventories")
        val source = File(root, "source").apply { mkdir() }
        val known = File(source, "known").apply { writeText("known") }
        val outside = File(root, "outside").apply { writeText("outside") }
        val identity = captureIdentity(source).encoded
        val encoder = java.util.Base64.getEncoder().withoutPadding()
        val escaped = buildString {
            appendLine("v1")
            append(encoder.encodeToString("../outside".toByteArray())).append('\t')
                .append("F\t").appendLine(captureIdentity(outside).encoded)
        }
        assertFalse(CleanupManifest.deleteVerified(source, identity, escaped) { Files.deleteIfExists(it) })
        assertEquals("known", known.readText())
        assertEquals("outside", outside.readText())

        val excessive = buildString {
            appendLine("v1")
            repeat(50_001) { append("AA\tF\tkey|0|0|true\n") }
        }
        assertFalse(CleanupManifest.deleteVerified(source, identity, excessive) { Files.deleteIfExists(it) })
        assertEquals("known", known.readText())
        assertTrue(source.isDirectory)
    }

    @Test fun legacyDirectoryWithoutInventoryFailsClosed() = runTest {
        val root = temp.newFolder("legacy-directory")
        val source = File(root, "source").apply { mkdir() }
        val nested = File(source, "nested").apply { mkdir() }
        File(nested, "keep").writeText("keep")
        val db = database()
        try {
            insert(db, OperationEntryEntity("legacy", 0, source.path, null, null,
                true, captureIdentity(source).encoded, EntryStatus.SOURCE_CLEANUP), root, "DELETE")
            coordinator(db, root).start("legacy")
            advanceUntilIdle()
            assertEquals(EntryStatus.PARTIAL, db.operationDao().read("legacy")!!.entries.single().state)
            assertEquals("keep", File(nested, "keep").readText())
        } finally {
            db.close()
        }
    }

    private fun File.writeTextAsNew(text: String): File = apply { writeText(text) }

    private fun stableDirectoryKey(file: File): String? = runCatching {
        Files.readAttributes(file.toPath(), BasicFileAttributes::class.java).fileKey()?.toString()
    }.getOrNull()

    private fun attributesWithoutKey(file: File): BasicFileAttributes {
        val original = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java)
        return object : BasicFileAttributes {
            override fun lastModifiedTime() = original.lastModifiedTime()
            override fun lastAccessTime() = original.lastAccessTime()
            override fun creationTime() = original.creationTime()
            override fun isRegularFile() = original.isRegularFile
            override fun isDirectory() = original.isDirectory
            override fun isSymbolicLink() = original.isSymbolicLink
            override fun isOther() = original.isOther
            override fun size() = original.size()
            override fun fileKey(): Any? = null
        }
    }

    private fun locations(root: File) = FakeStorageLocations(listOf(StorageRoot("r", "Root", root.path, false)))
    private fun database() = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FilesDatabase::class.java)
        .allowMainThreadQueries().setQueryExecutor(Runnable::run).setTransactionExecutor(Runnable::run).build()
    private fun coordinator(db: FilesDatabase, root: File, files: FileOperations = FileOperations(
        Dispatchers.Unconfined, StorageRootPolicy(locations(root)))) = OperationCoordinator(db.operationDao(), files,
        StorageRootPolicy(locations(root)), RecentOpensRepository(FakeRecentOpenDao(), clock,
            CoroutineScope(Dispatchers.Unconfined)), CoroutineScope(Dispatchers.Unconfined))
    private suspend fun insert(db: FilesDatabase, entry: OperationEntryEntity, destination: File, kind: String = "COPY"): String {
        db.operationDao().create(OperationEntity(entry.operationId, kind, destination.path, 0), listOf(entry))
        return entry.operationId
    }
}
