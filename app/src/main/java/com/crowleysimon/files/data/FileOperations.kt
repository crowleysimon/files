package com.crowleysimon.files.data

import com.crowleysimon.files.di.IoDispatcher
import com.crowleysimon.files.domain.NameError
import com.crowleysimon.files.domain.NameRules
import java.io.File
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class FileOpError {
    INVALID_NAME, INVALID_TARGET, EXISTS, NOT_FOUND, NOT_WRITABLE, IO, UNSUPPORTED, UNCHANGED,
    OUTSIDE_ROOT, ROOT_UNAVAILABLE, PARTIAL,
}

sealed interface FileResult {
    data class Success(val file: File) : FileResult
    data class Failure(val path: String, val error: FileOpError) : FileResult
}

data class OperationFailure(val path: String, val error: FileOpError, val target: String? = null)

data class OperationReport(
    val succeeded: List<String> = emptyList(),
    val failed: List<OperationFailure> = emptyList(),
    val cancelled: Boolean = false,
    val partial: List<OperationFailure> = emptyList(),
) {
    val allSucceeded: Boolean get() = failed.isEmpty() && partial.isEmpty() && !cancelled
}

typealias OperationProgress = (done: Int, total: Int, current: String) -> Unit
typealias OperationError = OperationFailure

@Singleton
class FileOperations @Inject constructor(
    @IoDispatcher private val io: CoroutineDispatcher,
    private val rootPolicy: StorageRootPolicy,
) {
    private var deleteEntry: (Path) -> Unit = { Files.deleteIfExists(it) }
    private var afterCommit: suspend () -> Unit = {}

    internal constructor(
        io: CoroutineDispatcher,
        rootPolicy: StorageRootPolicy,
        deleteEntry: (Path) -> Unit = { Files.deleteIfExists(it) },
        afterCommit: suspend () -> Unit = {},
    ) : this(io, rootPolicy) {
        this.deleteEntry = deleteEntry
        this.afterCommit = afterCommit
    }

    suspend fun createDirectory(parent: File, name: String): FileResult = withContext(io) {
        val nameError = NameRules.validate(name)
        if (nameError != null) return@withContext FileResult.Failure(parent.path, nameError.toFileOpError())
        val checkedParent = try { rootPolicy.destination(parent) } catch (error: Exception) {
            return@withContext FileResult.Failure(parent.path, error.toError())
        }
        if (!checkedParent.isDirectory) return@withContext FileResult.Failure(parent.path, FileOpError.INVALID_TARGET)
        if (!checkedParent.canWrite()) return@withContext FileResult.Failure(parent.path, FileOpError.NOT_WRITABLE)
        val target = File(checkedParent, name)
        if (exists(target)) return@withContext FileResult.Failure(target.path, FileOpError.EXISTS)
        if (!target.mkdir()) return@withContext FileResult.Failure(target.path, FileOpError.IO)
        FileResult.Success(target)
    }

    suspend fun rename(source: File, newName: String): FileResult = withContext(io) {
        try { rootPolicy.source(source) } catch (error: Exception) {
            return@withContext FileResult.Failure(source.path, error.toError())
        }
        if (!source.exists()) return@withContext FileResult.Failure(source.path, FileOpError.NOT_FOUND)
        val nameError = NameRules.validate(newName, originalName = source.name)
        if (nameError == NameError.Unchanged) return@withContext FileResult.Failure(source.path, FileOpError.UNCHANGED)
        if (nameError != null) return@withContext FileResult.Failure(source.path, FileOpError.INVALID_NAME)
        val parent = source.parentFile ?: return@withContext FileResult.Failure(source.path, FileOpError.INVALID_TARGET)
        if (!parent.canWrite()) return@withContext FileResult.Failure(source.path, FileOpError.NOT_WRITABLE)
        val target = File(parent, newName)
        if (exists(target)) return@withContext FileResult.Failure(target.path, FileOpError.EXISTS)
        try { Files.move(source.toPath(), target.toPath()) } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { return@withContext FileResult.Failure(source.path, FileOpError.IO) }
        FileResult.Success(target)
    }

    suspend fun copy(sources: List<File>, destination: File, onProgress: OperationProgress = { _, _, _ -> }): OperationReport =
        withContext(io) {
            validateDestination(destination, sources)?.let { return@withContext it }
            val result = mutableListOf<OperationFailure>()
            val succeeded = mutableListOf<String>()
            var done = 0
            var cancelled = false
            onProgress(0, sources.size, sources.firstOrNull()?.name.orEmpty())
            try {
                for (source in sources) {
                    coroutineContext.ensureActive()
                    val error = validateTransfer(source, destination)
                    if (error != null) result += OperationFailure(source.path, error, destination.path)
                    else {
                        val target = File(destination, source.name)
                        try {
                            copyEntry(source, target)
                            succeeded += source.path
                        } catch (cancelled: CancellationException) { throw cancelled
                        } catch (failure: Exception) {
                            result += OperationFailure(source.path, failure.toError(), target.path)
                        }
                    }
                    onProgress(++done, sources.size, source.name)
                }
            } catch (_: CancellationException) { cancelled = true }
            OperationReport(succeeded, result, cancelled)
        }

    suspend fun move(sources: List<File>, destination: File, onProgress: OperationProgress = { _, _, _ -> }): OperationReport =
        withContext(io) {
            validateDestination(destination, sources)?.let { return@withContext it }
            val failed = mutableListOf<OperationFailure>()
            val succeeded = mutableListOf<String>()
            val partial = mutableListOf<OperationFailure>()
            var done = 0
            var cancelled = false
            onProgress(0, sources.size, sources.firstOrNull()?.name.orEmpty())
            try {
                for (source in sources) {
                    coroutineContext.ensureActive()
                    val sameParent = source.parentFile?.canonicalPath == destination.canonicalPath
                    val error = if (sameParent) null else validateTransfer(source, destination)
                    if (error != null) failed += OperationFailure(source.path, error, destination.path)
                    else {
                        val target = File(destination, source.name)
                        val moved = sameParent || runCatching {
                            rootPolicy.destination(target)
                            Files.move(source.toPath(), target.toPath())
                        }.isSuccess
                        if (moved) succeeded += source.path
                        else {
                            val copied = try { copyEntry(source, target); true }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { false }
                            if (copied) {
                                // Do not abandon source cleanup when cancellation follows a copy.
                                withContext(NonCancellable) {
                                    try { deleteTree(rootPolicy.source(source)); succeeded += source.path }
                                    catch (_: Exception) {
                                        partial += OperationFailure(source.path, FileOpError.PARTIAL, target.path)
                                    }
                                }
                            } else failed += OperationFailure(source.path, FileOpError.IO, target.path)
                        }
                    }
                    onProgress(++done, sources.size, source.name)
                }
            } catch (_: CancellationException) { cancelled = true }
            OperationReport(succeeded, failed, cancelled, partial)
        }

    suspend fun delete(sources: List<File>, onProgress: OperationProgress = { _, _, _ -> }): OperationReport =
        withContext(io) {
            val failed = mutableListOf<OperationFailure>()
            val partial = mutableListOf<OperationFailure>()
            val succeeded = mutableListOf<String>()
            var done = 0
            var cancelled = false
            onProgress(0, sources.size, sources.firstOrNull()?.name.orEmpty())
            try {
                for (source in sources) {
                    coroutineContext.ensureActive()
                    try {
                        val checked = rootPolicy.source(source)
                        if (!checked.exists()) throw java.nio.file.NoSuchFileException(checked.path)
                        deleteTree(checked)
                        succeeded += source.path
                    } catch (stopped: CancellationException) {
                        partial += OperationFailure(source.path, FileOpError.PARTIAL)
                        throw stopped
                    } catch (failure: Exception) {
                        failed += OperationFailure(source.path, failure.toError())
                    }
                    onProgress(++done, sources.size, source.name)
                }
            } catch (_: CancellationException) { cancelled = true }
            OperationReport(succeeded, failed, cancelled, partial)
        }

    suspend fun prepareDestination(destination: File, sources: List<File>): String? = withContext(io) {
        if (!rootPolicy.destination(destination).isDirectory) throw IOException("Destination is not a directory")
        val conflict = sources.map { File(destination, it.name) }.firstOrNull(::exists)
        if (conflict != null) return@withContext "CONFLICT"
        if (sources.any { destination.canonicalFile.toPath().startsWith(rootPolicy.source(it).toPath()) }) {
            return@withContext "INSIDE_TARGET"
        }
        null
    }

    suspend fun stageEntry(source: File, stage: File, destination: File, stopRequested: () -> Boolean = { false }) = withContext(io) {
        rootPolicy.source(source)
        rootPolicy.destination(destination)
        requireInside(destination, stage)
        if (exists(stage)) throw FileAlreadyExistsException(stage.path)
        copyEntry(source, stage, stopRequested)
    }

    suspend fun commitStaged(stage: File, target: File, destination: File) = withContext(io) {
        val checked = rootPolicy.destination(destination)
        requireInside(checked, stage)
        rootPolicy.destination(target)
        if (target.parentFile?.canonicalFile != checked.canonicalFile) throw OutsideStorageException()
        if (exists(target)) throw FileAlreadyExistsException(target.path)
        if (!stage.exists()) throw NoSuchFileException(stage)
        Files.move(stage.toPath(), target.toPath())
        afterCommit()
    }

    suspend fun cleanup(source: File) = withContext(NonCancellable + io) {
        deleteTree(rootPolicy.source(source))
    }

    /** Interrupted user-directory cleanup is never a recursive catch-all delete. */
    internal suspend fun cleanupWithManifest(source: File, identity: String, manifest: String?): Boolean =
        withContext(NonCancellable + io) {
            CleanupManifest.deleteVerified(rootPolicy.source(source), identity, manifest, deleteEntry)
        }

    private fun validateDestination(destination: File, sources: List<File>): OperationReport? = try {
        rootPolicy.destination(destination)
        sources.forEach { rootPolicy.source(it) }
        when {
            !destination.isDirectory -> OperationReport(failed = sources.map { OperationFailure(it.path, FileOpError.INVALID_TARGET, destination.path) })
            !destination.canWrite() -> OperationReport(failed = sources.map { OperationFailure(it.path, FileOpError.NOT_WRITABLE, destination.path) })
            else -> null
        }
    } catch (failure: Exception) {
        OperationReport(failed = sources.map { OperationFailure(it.path, failure.toError(), destination.path) })
    }

    private fun validateTransfer(source: File, destination: File): FileOpError? = try {
        if (!source.exists()) return FileOpError.NOT_FOUND
        if (Files.isSymbolicLink(source.toPath())) return FileOpError.UNSUPPORTED
        if (exists(File(destination, source.name))) return FileOpError.EXISTS
        val sourcePath = rootPolicy.source(source).canonicalPath
        val destinationPath = rootPolicy.destination(destination).canonicalPath
        if (destinationPath == sourcePath || destinationPath.startsWith(sourcePath + File.separator)) FileOpError.INVALID_TARGET else null
    } catch (failure: Exception) { failure.toError() }

    private fun requireInside(destination: File, child: File) {
        val base = rootPolicy.destination(destination).toPath()
        val path = rootPolicy.destination(child).toPath()
        if (!path.startsWith(base) || path == base) throw OutsideStorageException()
    }

    private suspend fun copyEntry(source: File, target: File, stop: () -> Boolean = { false }) {
        coroutineContext.ensureActive()
        if (stop()) throw EntryCancelledException()
        if (Files.isSymbolicLink(source.toPath())) throw SymlinkException()
        if (source.isDirectory) {
            if (!target.mkdir()) throw IOException("Unable to create staging directory")
            try {
                val children = source.listFiles() ?: throw IOException("Unreadable directory")
                children.sortedBy(File::getName).forEach { child ->
                    if (exists(File(target, child.name))) throw FileAlreadyExistsException(File(target, child.name).path)
                    copyEntry(child, File(target, child.name), stop)
                }
                target.setLastModified(source.lastModified())
            } catch (error: Exception) {
                try { deleteTree(target, checkCancellation = false) } catch (_: Exception) { }
                throw error
            }
        } else copyFile(source, target, stop)
    }

    private suspend fun copyFile(source: File, target: File, stop: () -> Boolean = { false }) {
        val parent = target.parentFile ?: throw IOException("Target has no parent")
        val temp = File(parent, ".${target.name}.files-tmp-${UUID.randomUUID()}")
        try {
            source.inputStream().buffered(COPY_BUFFER).use { input ->
                temp.outputStream().buffered(COPY_BUFFER).use { output ->
                    val buffer = ByteArray(COPY_BUFFER)
                    while (true) {
                        coroutineContext.ensureActive()
                        if (stop()) throw EntryCancelledException()
                        val read = input.read(buffer)
                        if (read < 0) {
                            coroutineContext.ensureActive()
                            if (stop()) throw EntryCancelledException()
                            break
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                    coroutineContext.ensureActive()
                    if (stop()) throw EntryCancelledException()
                }
            }
            temp.setLastModified(source.lastModified())
            Files.move(temp.toPath(), target.toPath())
        } finally { if (temp.exists()) temp.delete() }
    }

    private suspend fun deleteTree(file: File, checkCancellation: Boolean = true) {
        if (!file.exists()) return
        val context = if (checkCancellation) coroutineContext else null
        Files.walkFileTree(file.toPath(), object : SimpleFileVisitor<Path>() {
            override fun visitFile(path: Path, attrs: BasicFileAttributes): FileVisitResult {
                context?.ensureActive(); deleteEntry(path); return FileVisitResult.CONTINUE
            }
            override fun postVisitDirectory(dir: Path, error: IOException?): FileVisitResult {
                context?.ensureActive(); if (error != null) throw error
                Files.deleteIfExists(dir); return FileVisitResult.CONTINUE
            }
        })
    }

    companion object {
        const val COPY_BUFFER = 64 * 1024
        const val MAX_OPERATION_PATHS = 10_000
        fun stageRoot(destination: File, operationId: String) = File(destination, ".$operationId.files-stage")
    }
}

class EntryCancelledException : CancellationException("Operation cancellation requested")
private class SymlinkException : IOException("Symbolic links are not supported")

internal fun Throwable.toError(): FileOpError = when (this) {
    is kotlin.io.NoSuchFileException, is NoSuchFileException, is java.io.FileNotFoundException -> FileOpError.NOT_FOUND
    is FileAlreadyExistsException -> FileOpError.EXISTS
    is OutsideStorageException -> FileOpError.OUTSIDE_ROOT
    is StorageUnavailableException -> FileOpError.ROOT_UNAVAILABLE
    is SecurityException, is java.nio.file.AccessDeniedException -> FileOpError.NOT_WRITABLE
    is SymlinkException -> FileOpError.UNSUPPORTED
    else -> FileOpError.IO
}

private fun exists(file: File): Boolean = Files.exists(file.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)
private fun NameError.toFileOpError(): FileOpError = when (this) {
    NameError.Empty, NameError.PathSeparator, NameError.TooLong, NameError.Reserved -> FileOpError.INVALID_NAME
    NameError.Unchanged -> FileOpError.UNCHANGED
}
