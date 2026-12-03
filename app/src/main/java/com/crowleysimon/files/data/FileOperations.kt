package com.crowleysimon.files.data

import com.crowleysimon.files.di.IoDispatcher
import com.crowleysimon.files.domain.NameError
import com.crowleysimon.files.domain.NameRules
import java.io.File
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class FileOpError {
    INVALID_NAME,
    INVALID_TARGET,
    EXISTS,
    NOT_FOUND,
    NOT_WRITABLE,
    IO,
    UNSUPPORTED,
    UNCHANGED,
}

sealed interface FileResult {
    data class Success(val file: File) : FileResult
    data class Failure(val path: String, val error: FileOpError) : FileResult
}

data class OperationFailure(
    val path: String,
    val error: FileOpError,
    val target: String? = null,
)

data class OperationReport(
    val succeeded: List<String> = emptyList(),
    val failed: List<OperationFailure> = emptyList(),
    val cancelled: Boolean = false,
) {
    val allSucceeded: Boolean get() = failed.isEmpty() && !cancelled
}

typealias OperationProgress = (done: Int, total: Int, current: String) -> Unit

/**
 * Filesystem work happens here, never in a ViewModel. Every public entry point
 * switches to [io]; tests can pass a deterministic dispatcher and a temp root.
 *
 * Copying never replaces an existing path. A file is written to a hidden
 * sibling and moved into place without REPLACE_EXISTING, so a crash leaves at
 * most a temp file. A failed directory copy is removed as a unit.
 */
@Singleton
class FileOperations @Inject constructor(
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun createDirectory(parent: File, name: String): FileResult = withContext(io) {
        val nameError = NameRules.validate(name)
        if (nameError != null) return@withContext FileResult.Failure(parent.path, nameError.toFileOpError())
        if (!parent.isDirectory) return@withContext FileResult.Failure(parent.path, FileOpError.INVALID_TARGET)
        if (!parent.canWrite()) return@withContext FileResult.Failure(parent.path, FileOpError.NOT_WRITABLE)
        val target = File(parent, name)
        if (target.exists()) return@withContext FileResult.Failure(target.path, FileOpError.EXISTS)
        if (!target.mkdir()) return@withContext FileResult.Failure(target.path, FileOpError.IO)
        FileResult.Success(target)
    }

    suspend fun rename(source: File, newName: String): FileResult = withContext(io) {
        if (!source.exists()) return@withContext FileResult.Failure(source.path, FileOpError.NOT_FOUND)
        val nameError = NameRules.validate(newName, originalName = source.name)
        if (nameError == NameError.Unchanged) {
            return@withContext FileResult.Failure(source.path, FileOpError.UNCHANGED)
        }
        if (nameError != null) return@withContext FileResult.Failure(source.path, FileOpError.INVALID_NAME)
        val parent = source.parentFile
            ?: return@withContext FileResult.Failure(source.path, FileOpError.INVALID_TARGET)
        if (!parent.canWrite()) return@withContext FileResult.Failure(source.path, FileOpError.NOT_WRITABLE)
        val target = File(parent, newName)
        if (target.exists()) return@withContext FileResult.Failure(target.path, FileOpError.EXISTS)
        try {
            Files.move(source.toPath(), target.toPath())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withContext FileResult.Failure(source.path, FileOpError.IO)
        }
        FileResult.Success(target)
    }

    suspend fun copy(
        sources: List<File>,
        destination: File,
        onProgress: OperationProgress = { _, _, _ -> },
    ): OperationReport = withContext(io) {
        if (!destination.isDirectory) {
            return@withContext OperationReport(failed = sources.map { OperationFailure(it.path, FileOpError.INVALID_TARGET, destination.path) })
        }
        if (!destination.canWrite()) {
            return@withContext OperationReport(failed = sources.map { OperationFailure(it.path, FileOpError.NOT_WRITABLE, destination.path) })
        }
        val total = sources.size
        onProgress(0, total, sources.firstOrNull()?.name.orEmpty())
        val succeeded = mutableListOf<String>()
        val failed = mutableListOf<OperationFailure>()
        var done = 0
        try {
            for (source in sources) {
                coroutineContext.ensureActive()
                val refusal = validateTransfer(source, destination)
                if (refusal != null) {
                    failed += OperationFailure(source.path, refusal, destination.path)
                } else {
                    val target = File(destination, source.name)
                    try {
                        copyEntry(source, target)
                        succeeded += source.path
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // copyEntry removes anything it created. Never delete a
                        // path here: a same-name file may have appeared between
                        // validation and the copy.
                        failed += OperationFailure(source.path, FileOpError.IO, target.path)
                    }
                }
                done++
                onProgress(done, total, source.name)
            }
        } catch (_: CancellationException) {
            return@withContext OperationReport(succeeded, failed, cancelled = true)
        }
        OperationReport(succeeded, failed)
    }

    suspend fun move(
        sources: List<File>,
        destination: File,
        onProgress: OperationProgress = { _, _, _ -> },
    ): OperationReport = withContext(io) {
        if (!destination.isDirectory) {
            return@withContext OperationReport(failed = sources.map { OperationFailure(it.path, FileOpError.INVALID_TARGET, destination.path) })
        }
        if (!destination.canWrite()) {
            return@withContext OperationReport(failed = sources.map { OperationFailure(it.path, FileOpError.NOT_WRITABLE, destination.path) })
        }
        val total = sources.size
        onProgress(0, total, sources.firstOrNull()?.name.orEmpty())
        val succeeded = mutableListOf<String>()
        val failed = mutableListOf<OperationFailure>()
        var done = 0
        try {
            for (source in sources) {
                coroutineContext.ensureActive()
                val sameParent = source.parentFile?.canonicalPath == destination.canonicalPath
                val refusal = if (sameParent) null else validateTransfer(source, destination)
                if (sameParent) {
                    succeeded += source.path
                } else if (refusal != null) {
                    failed += OperationFailure(source.path, refusal, destination.path)
                } else {
                    val target = File(destination, source.name)
                    val moved = try {
                        Files.move(source.toPath(), target.toPath())
                        true
                    } catch (_: Exception) {
                        false
                    }
                    if (moved) {
                        succeeded += source.path
                    } else {
                        val copied = try {
                            copyEntry(source, target)
                            true
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            failed += OperationFailure(source.path, FileOpError.IO, target.path)
                            false
                        }
                        if (copied) {
                            // The destination is complete before the source is removed. If removal
                            // fails part-way, keep the destination so no data is lost; report the
                            // move as failed and let the user reconcile the leftover source.
                            try {
                                deleteTree(source, checkCancellation = false)
                                succeeded += source.path
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                failed += OperationFailure(source.path, FileOpError.IO, target.path)
                            }
                        }
                    }
                }
                done++
                onProgress(done, total, source.name)
            }
        } catch (_: CancellationException) {
            return@withContext OperationReport(succeeded, failed, cancelled = true)
        }
        OperationReport(succeeded, failed)
    }

    suspend fun delete(
        sources: List<File>,
        onProgress: OperationProgress = { _, _, _ -> },
    ): OperationReport = withContext(io) {
        val total = sources.size
        onProgress(0, total, sources.firstOrNull()?.name.orEmpty())
        val succeeded = mutableListOf<String>()
        val failed = mutableListOf<OperationFailure>()
        var done = 0
        try {
            for (source in sources) {
                coroutineContext.ensureActive()
                if (!source.exists()) {
                    failed += OperationFailure(source.path, FileOpError.NOT_FOUND)
                } else {
                    try {
                        deleteTree(source)
                        succeeded += source.path
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failed += OperationFailure(source.path, FileOpError.IO)
                    }
                }
                done++
                onProgress(done, total, source.name)
            }
        } catch (_: CancellationException) {
            return@withContext OperationReport(succeeded, failed, cancelled = true)
        }
        OperationReport(succeeded, failed)
    }

    private fun validateTransfer(source: File, destination: File): FileOpError? {
        if (!source.exists()) return FileOpError.NOT_FOUND
        if (Files.isSymbolicLink(source.toPath())) return FileOpError.UNSUPPORTED
        val target = File(destination, source.name)
        if (target.exists()) return FileOpError.EXISTS
        val sourcePath = source.canonicalPath
        val destinationPath = destination.canonicalPath
        if (destinationPath == sourcePath || destinationPath.startsWith(sourcePath + File.separator)) {
            return FileOpError.INVALID_TARGET
        }
        return null
    }

    private suspend fun copyEntry(source: File, target: File) {
        coroutineContext.ensureActive()
        if (Files.isSymbolicLink(source.toPath())) throw IOException("symlink")
        if (source.isDirectory) {
            // mkdir() only returns true when this copy created the directory. If
            // it already existed, leave it untouched and report a conflict.
            if (!target.mkdir()) throw IOException("directory exists")
            try {
                val children = source.listFiles() ?: throw IOException("unreadable directory")
                for (child in children) {
                    val childTarget = File(target, child.name)
                    if (childTarget.exists()) throw FileAlreadyExistsException(childTarget.path)
                    copyEntry(child, childTarget)
                }
                target.setLastModified(source.lastModified())
            } catch (error: Exception) {
                // Clean up only the tree this copy created. The caller must not
                // delete a pre-existing target after a failed copy.
                try { deleteTree(target, checkCancellation = false) } catch (_: Exception) { }
                throw error
            }
        } else {
            copyFile(source, target)
        }
    }

    private suspend fun copyFile(source: File, target: File) {
        val parent = target.parentFile ?: throw IOException("target has no parent")
        val temp = File(parent, ".${target.name}.files-tmp-${UUID.randomUUID()}")
        try {
            source.inputStream().use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
            temp.setLastModified(source.lastModified())
            try {
                Files.move(temp.toPath(), target.toPath())
            } catch (_: FileAlreadyExistsException) {
                throw FileAlreadyExistsException(target.path)
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private suspend fun deleteTree(file: File, checkCancellation: Boolean = true) {
        if (!file.exists()) return
        val context = if (checkCancellation) coroutineContext else null
        Files.walkFileTree(
            file.toPath(),
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(path: Path, attrs: BasicFileAttributes): FileVisitResult {
                    context?.ensureActive()
                    Files.deleteIfExists(path)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(dir: Path, error: IOException?): FileVisitResult {
                    context?.ensureActive()
                    if (error != null) throw error
                    Files.deleteIfExists(dir)
                    return FileVisitResult.CONTINUE
                }
            },
        )
    }
}

private fun NameError.toFileOpError(): FileOpError = when (this) {
    NameError.Empty, NameError.PathSeparator, NameError.TooLong, NameError.Reserved -> FileOpError.INVALID_NAME
    NameError.Unchanged -> FileOpError.UNCHANGED
}
