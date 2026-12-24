package com.crowleysimon.files.data

import com.crowleysimon.files.di.ApplicationScope
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Singleton
class OperationCoordinator @Inject constructor(
    private val dao: OperationDao,
    private val files: FileOperations,
    private val roots: StorageRootPolicy,
    private val recents: RecentOpensRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val jobs = ConcurrentHashMap<String, Job>()
    private val cancelRequests = ConcurrentHashMap.newKeySet<String>()
    private var readIdentity: (File, Boolean?) -> FileIdentity = ::captureIdentity

    internal constructor(
        dao: OperationDao,
        files: FileOperations,
        roots: StorageRootPolicy,
        recents: RecentOpensRepository,
        scope: CoroutineScope,
        readIdentity: (File, Boolean?) -> FileIdentity,
    ) : this(dao, files, roots, recents, scope) {
        this.readIdentity = readIdentity
    }

    fun observe(id: String): Flow<OperationWithEntries?> = combine(
        dao.observeOperation(id), dao.observeEntries(id),
    ) { operation, entries -> operation?.let { OperationWithEntries(it, entries) } }

    suspend fun create(kind: String, sources: List<String>, destination: String?): String {
        require(kind in setOf("COPY", "MOVE", "DELETE"))
        require((kind == "DELETE") == (destination == null))
        require(sources.isNotEmpty() && sources.size <= FileOperations.MAX_OPERATION_PATHS)
        val id = UUID.randomUUID().toString()
        val directory = destination?.let { roots.destination(File(it)) }
        val entries = sources.distinct().mapIndexed { index, raw ->
            val source = roots.source(File(raw)).canonicalFile
            val identity = readIdentity(source, null)
            val target = directory?.let { File(it, source.name).canonicalFile }
            val stage = directory?.let { stageRoot(it, id).resolve(index.toString()).canonicalFile }
            val manifest = if (kind == "COPY") null else CleanupManifest.capture(source)
            if (kind != "COPY" && source.isDirectory && manifest == null) throw IOException("Source inventory is unavailable")
            OperationEntryEntity(id, index, source.path, target?.path, stage?.path,
                source.isDirectory, identity.encoded, cleanupManifest = manifest)
        }
        dao.create(OperationEntity(id, kind, directory?.path, System.currentTimeMillis()), entries)
        start(id)
        return id
    }

    fun recoverAll() {
        scope.launch {
            runCatching { dao.incompleteIds() }.getOrDefault(emptyList()).forEach(::start)
        }
    }

    fun start(id: String) {
        val job = synchronized(jobs) {
            if (jobs[id]?.isActive == true) return
            scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) { process(id) }.also { jobs[id] = it }
        }
        job.invokeOnCompletion { jobs.remove(id, job) }
        job.start()
    }

    suspend fun cancel(id: String) {
        val operation = dao.operation(id) ?: return
        if (operation.state in terminalStates) return
        cancelRequests += id
        dao.requestCancel(id)
        if (dao.operation(id)?.state !in terminalStates) start(id)
    }

    suspend fun acknowledge(id: String) = dao.acknowledge(id)

    private suspend fun process(id: String) {
        val initial = dao.read(id) ?: return
        if (initial.operation.cancelRequested) cancelRequests += id
        if (initial.operation.state in terminalStates) return
        if (initial.operation.state != OperationStatus.CANCELLING) dao.updateState(id, OperationStatus.RUNNING)
        try {
            initial.entries.forEach { original ->
                val current = dao.read(id) ?: return
                val latest = current.entries.firstOrNull { it.ordinal == original.ordinal } ?: return
                if (latest.state !in activeStates) return@forEach
                if (current.operation.cancelRequested && latest.state in setOf(EntryStatus.PENDING, EntryStatus.STAGING)) {
                    discardStage(current.operation, latest)
                    mark(latest, EntryStatus.FAILED, FileOpError.IO)
                    return@forEach
                }
                reconcile(current.operation, latest)
            }
        } finally {
            val settled = dao.read(id) ?: return
            val committed = settled.entries.filter { entry ->
                when (settled.operation.kind) {
                    "DELETE" -> stateCommitted(entry.state)
                    else -> stateCommitted(entry.state) &&
                        committedTargetMatches(settled.operation, entry.target?.let(::File), entry)
                }
            }
            // Reconcile both successes and partial mutations, even after cancellation.
            runCatching {
                recents.reconcileAfterOperation(settled.operation.kind, settled.operation.destination,
                    settled.entries.map { it.source }, committed.map { it.source },
                    settled.entries.filter { it.state == EntryStatus.PARTIAL }.map { it.source })
            }
            dao.updateState(id, if (settled.operation.cancelRequested) OperationStatus.CANCELLED else OperationStatus.DONE)
            settled.operation.destination?.let { cleanupStageRoot(File(it), id) }
            cancelRequests -= id
        }
    }

    private suspend fun reconcile(operation: OperationEntity, entry: OperationEntryEntity) {
        val source = File(entry.source)
        val target = entry.target?.let(::File)
        // Restored journal paths are untrusted until checked against the roots
        // approved now, not the roots that happened to exist when work began.
        runCatching {
            roots.source(source)
            operation.destination?.let { roots.destination(File(it)) }
            target?.let { roots.destination(it) }
        }.onFailure {
            mark(entry, EntryStatus.PARTIAL, it.toError())
            return
        }
        when (entry.state) {
            EntryStatus.COMMITTING -> {
                if (committedTargetMatches(operation, target, entry)) {
                    // The rename committed before its checkpoint. A validated target
                    // exists whether or not the source was subsequently removed.
                    advance(entry, EntryStatus.TARGET_COMMITTED)
                    reconcile(operation, dao.entries(entry.operationId).single { it.ordinal == entry.ordinal })
                } else {
                    val stageExists = expectedStage(operation, entry)?.let { stage ->
                        stage.exists() && stage.parentFile?.let { ownsStage(it, operation.id) } == true
                    } == true
                    if (source.exists() && target?.exists() != true && matchesIdentity(source, entry.identity, entry.directory) && stageExists) {
                        resumeCommit(operation, entry)
                    } else {
                        // An absent target alone is ambiguous. Never infer success and
                        // delete a source when the staging artifact was lost.
                        mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL)
                    }
                }
            }
            EntryStatus.TARGET_COMMITTED -> when {
                !committedTargetMatches(operation, target, entry) -> mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL)
                operation.kind != "COPY" && source.exists() && (
                    !matchesIdentity(source, entry.identity, entry.directory) ||
                        (entry.directory && !CleanupManifest.isCurrent(source, entry.cleanupManifest))
                    ) ->
                    mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL)
                operation.kind == "COPY" -> advance(entry, EntryStatus.SUCCEEDED)
                else -> {
                    advance(entry, EntryStatus.SOURCE_CLEANUP)
                    cleanupSource(operation, entry)
                }
            }
            EntryStatus.SOURCE_CLEANUP -> cleanupSource(operation, entry)
            EntryStatus.PARTIAL -> Unit
            EntryStatus.PENDING, EntryStatus.STAGING -> begin(operation, entry)
            EntryStatus.STAGED -> resumeCommit(operation, entry)
        }
    }

    private suspend fun begin(operation: OperationEntity, entry: OperationEntryEntity) {
        val source = File(entry.source)
        if (!matchesIdentity(source, entry.identity, entry.directory) || Files.isSymbolicLink(source.toPath())) {
            mark(entry, EntryStatus.FAILED, if (!source.exists()) FileOpError.NOT_FOUND else FileOpError.IO)
            return
        }
        runCatching {
            roots.source(source)
            if (operation.kind != "COPY" && entry.directory && !CleanupManifest.isCurrent(source, entry.cleanupManifest)) {
                throw IOException("Source changed or inventory is missing")
            }
            if (operation.kind == "DELETE") {
                advance(entry, EntryStatus.SOURCE_CLEANUP)
                cleanupSource(operation, entry)
            } else {
                val destination = roots.destination(File(operation.destination ?: throw StorageUnavailableException()))
                val target = File(entry.target ?: throw IOException("Missing target"))
                if (target.parentFile?.canonicalFile != destination.canonicalFile) throw OutsideStorageException()
                if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS)) throw java.nio.file.FileAlreadyExistsException(target.path)
                if (destination.canonicalFile.toPath().startsWith(source.canonicalFile.toPath())) throw OutsideStorageException()
                val stage = File(entry.stage ?: throw IOException("Missing stage"))
                val stageParent = stage.parentFile ?: throw IOException("Missing stage parent")
                if (!stageParent.exists() && !stageParent.mkdirs() && !stageParent.isDirectory) throw IOException("Unable to create operation stage")
                if (!ownsStage(stageParent, operation.id, create = true)) throw IOException("Unowned operation stage")
                advance(entry, EntryStatus.STAGING)
                files.stageEntry(source, stage, destination) { cancelRequests.contains(entry.operationId) }
                if (operation.kind != "COPY" && entry.directory && !CleanupManifest.isCurrent(source, entry.cleanupManifest)) {
                    throw IOException("Source changed during staging")
                }
                advance(entry, EntryStatus.STAGED)
                resumeCommit(operation, entry)
            }
        }.onFailure {
            discardStage(operation, entry)
            val error = it.toError()
            mark(entry, EntryStatus.FAILED, error)
        }
    }

    private suspend fun resumeCommit(operation: OperationEntity, entry: OperationEntryEntity) {
        val target = File(entry.target ?: return mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL))
        val stage = expectedStage(operation, entry)
            ?: return mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL)
        val source = File(entry.source)
        if (!matchesIdentity(source, entry.identity, entry.directory) || Files.isSymbolicLink(source.toPath())) {
            discardStage(operation, entry)
            mark(entry, EntryStatus.FAILED, if (!source.exists()) FileOpError.NOT_FOUND else FileOpError.IO)
            return
        }
        val stageParent = stage.parentFile ?: return mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL)
        if (!stage.exists() || Files.isSymbolicLink(stage.toPath()) || !ownsStage(stageParent, operation.id)) {
            mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL)
            return
        }
        if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            discardStage(operation, entry)
            mark(entry, EntryStatus.FAILED, FileOpError.EXISTS)
            return
        }
        runCatching {
            // The staged copy has a different file key from a cross-volume source.
            // Its rename to the visible target preserves this committed identity.
            // Once the pre-commit checkpoint is durable, publish the target and its
            // post-commit checkpoint together even if cancellation races the rename.
            withContext(NonCancellable) {
                dao.prepareCommit(entry.operationId, entry.ordinal, readIdentity(stage, entry.directory).encoded,
                    entry.cleanupManifest)
                files.commitStaged(stage, target, File(operation.destination ?: throw StorageUnavailableException()))
                advance(entry, EntryStatus.TARGET_COMMITTED)
            }
            reconcile(operation, dao.entries(entry.operationId).single { it.ordinal == entry.ordinal })
        }.onFailure {
            // A filesystem commit can succeed while its journal checkpoint fails.
            // Never roll that visible rename back to FAILED. Re-read the durable
            // entry and eagerly settle the matching committed target, including
            // normal inventory-guarded source cleanup when the source remains.
            val current = runCatching {
                dao.entries(entry.operationId).single { it.ordinal == entry.ordinal }
            }.getOrNull()
            if (current != null &&
                current.state in setOf(EntryStatus.COMMITTING, EntryStatus.TARGET_COMMITTED, EntryStatus.SOURCE_CLEANUP) &&
                committedTargetMatches(operation, target, current)
            ) {
                reconcile(operation, current)
            } else {
                mark(entry, EntryStatus.FAILED, it.toError())
            }
        }
    }

    private suspend fun cleanupSource(operation: OperationEntity, entry: OperationEntryEntity) {
        if (operation.kind == "COPY") { advance(entry, EntryStatus.SUCCEEDED); return }
        val source = File(entry.source)
        if (!source.exists()) {
            val settled = operation.kind == "DELETE" ||
                committedTargetMatches(operation, entry.target?.let(::File), entry)
            advance(entry, if (settled) EntryStatus.SUCCEEDED else EntryStatus.PARTIAL,
                if (settled) null else FileOpError.PARTIAL.name)
            return
        }
        if (!entry.directory && !matchesIdentity(source, entry.identity, entry.directory)) {
            mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL)
            return
        }
        if (entry.directory && entry.cleanupManifest == null) {
            // Version-two journal rows cannot justify recursive cleanup.
            mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL)
            return
        }
        runCatching {
            operation.destination?.let { roots.destination(File(it)) }
            roots.source(source)
            val target = entry.target?.let(::File)
            if (operation.kind == "MOVE" && !committedTargetMatches(operation, target, entry)) throw IOException("Committed target changed")
            val cleaned = if (entry.directory) {
                files.cleanupWithManifest(source, entry.identity, entry.cleanupManifest)
            } else {
                files.cleanup(source)
                true
            }
            if (!cleaned) throw IOException("Source differs from original inventory")
        }
            .onSuccess { advance(entry, EntryStatus.SUCCEEDED) }
            .onFailure { mark(entry, EntryStatus.PARTIAL, FileOpError.PARTIAL) }
    }

    private suspend fun discardStage(operation: OperationEntity, entry: OperationEntryEntity) {
        val stage = expectedStage(operation, entry) ?: return
        val stageParent = stage.parentFile ?: return
        if (stage.exists() && ownsStage(stageParent, operation.id)) runCatching { files.cleanup(stage) }
    }

    private fun expectedStage(operation: OperationEntity, entry: OperationEntryEntity): File? {
        val destination = operation.destination ?: return null
        val expected = stageRoot(File(destination), operation.id).resolve(entry.ordinal.toString()).canonicalFile
        return expected.takeIf { entry.stage?.let(::File)?.canonicalFile == it }
    }

    private fun committedTargetMatches(
        operation: OperationEntity,
        target: File?,
        entry: OperationEntryEntity,
    ): Boolean = runCatching {
        val destination = operation.destination?.let { roots.destination(File(it)).canonicalFile }
            ?: return false
        target != null && target.parentFile?.canonicalFile == destination &&
            target.exists() && entry.committedIdentity?.let {
                matchesIdentity(target, it, entry.directory)
            } == true
    }.getOrDefault(false)

    private fun matchesIdentity(file: File, expected: String, expectedDirectory: Boolean?): Boolean = runCatching {
        readIdentity(file, expectedDirectory).encoded == expected
    }.getOrDefault(false)

    private suspend fun advance(entry: OperationEntryEntity, next: String, error: String? = null) =
        dao.updateEntry(entry.operationId, entry.ordinal, next, error)

    private suspend fun mark(entry: OperationEntryEntity, next: String, error: FileOpError = FileOpError.IO) =
        dao.updateEntry(entry.operationId, entry.ordinal, next, error.name)

    private fun ownsStage(root: File, id: String, create: Boolean = false): Boolean {
        val marker = File(root, ".operation-owner")
        if (Files.isSymbolicLink(root.toPath()) || Files.isSymbolicLink(marker.toPath())) return false
        if (!marker.exists()) {
            if (!create || !marker.createNewFile()) return false
            marker.writeText(id)
        }
        return runCatching { marker.readText() == id }.getOrDefault(false)
    }

    private fun cleanupStageRoot(destination: File, id: String) {
        val root = stageRoot(destination, id)
        if (root.exists()) runCatching {
            roots.contain(root)
            if (!ownsStage(root, id)) return
            if (File(root, ".operation-owner").delete()) root.delete()
        }
    }

    companion object {
        private val terminalStates = setOf(OperationStatus.DONE, OperationStatus.CANCELLED)
        private val activeStates = setOf(EntryStatus.PENDING, EntryStatus.STAGING, EntryStatus.STAGED,
            EntryStatus.COMMITTING, EntryStatus.TARGET_COMMITTED, EntryStatus.SOURCE_CLEANUP)
        private fun stateCommitted(state: String) = state in setOf(EntryStatus.SUCCEEDED, EntryStatus.PARTIAL,
            EntryStatus.TARGET_COMMITTED, EntryStatus.SOURCE_CLEANUP)

        fun report(journal: OperationWithEntries) = report(journal.entries).copy(
            cancelled = journal.operation.state == OperationStatus.CANCELLED,
        )

        fun report(entries: List<OperationEntryEntity>) = OperationReport(
            succeeded = entries.filter { it.state == EntryStatus.SUCCEEDED }.map { it.source },
            failed = entries.filter { it.state == EntryStatus.FAILED }.map { OperationFailure(it.source, errorOf(it.error), it.target) },
            partial = entries.filter { it.state == EntryStatus.PARTIAL }.map { OperationFailure(it.source, errorOf(it.error), it.target) },
        )

        fun stageRoot(destination: File, operationId: String) = File(destination, ".$operationId.files-stage")
        private fun errorOf(value: String?) = runCatching { FileOpError.valueOf(value ?: FileOpError.IO.name) }.getOrDefault(FileOpError.IO)
    }
}
