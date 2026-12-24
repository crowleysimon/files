package com.crowleysimon.files.data

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.Base64

/**
 * The original source descendants needed to safely finish a directory cleanup.
 * Directory timestamps and sizes are not stable during partial deletion. Their
 * non-null file keys are useful only together with this complete inventory.
 */
internal object CleanupManifest {
    private const val VERSION = "v1"
    private const val MAX_DESCENDANTS = 50_000
    private val encoder = Base64.getEncoder().withoutPadding()
    private val decoder = Base64.getDecoder()

    private data class Record(val relative: String, val identity: String, val directory: Boolean)

    fun capture(root: File): String? {
        if (!root.isDirectory || Files.isSymbolicLink(root.toPath())) return VERSION
        if (stableDirectoryKey(root) == null) return null
        val records = mutableListOf<Record>()
        return runCatching {
            Files.walkFileTree(root.toPath(), object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    record(dir, attrs)
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    record(file, attrs)
                    return FileVisitResult.CONTINUE
                }

                private fun record(path: Path, attrs: BasicFileAttributes) {
                    if (path == root.toPath()) return
                    val file = path.toFile()
                    if (attrs.isSymbolicLink || (!attrs.isRegularFile && !attrs.isDirectory)) {
                        throw IOException("Unsupported source entry")
                    }
                    if (attrs.isDirectory && stableDirectoryKey(file) == null) {
                        throw IOException("Unstable source directory identity")
                    }
                    if (records.size >= MAX_DESCENDANTS) throw IOException("Cleanup inventory too large")
                    val relative = root.toPath().relativize(path).joinToString("/") { it.toString() }
                    records += Record(relative, identityFromAttributes(attrs, attrs.isDirectory).encoded, attrs.isDirectory)
                }
            })
            buildString {
                appendLine(VERSION)
                records.sortedBy(Record::relative).forEach { record ->
                    append(encode(record.relative)).append('\t')
                        .append(if (record.directory) 'D' else 'F').append('\t')
                        .appendLine(record.identity)
                }
            }
        }.getOrNull()
    }

    fun isCurrent(root: File, expected: String?): Boolean =
        expected != null && capture(root) == expected

    /**
     * Deletes only known, still-identical leaves and then empty known ancestors.
     * Missing known entries may have been removed by the interrupted attempt.
     * Any unknown, replaced, modified, or linked entry preserves the whole result
     * as partial. No recursive cleanup is authorized by a directory file key.
     */
    fun deleteVerified(root: File, rootIdentity: String, encoded: String?, deleteEntry: (Path) -> Unit): Boolean {
        if (!root.isDirectory || Files.isSymbolicLink(root.toPath())) return false
        if (!sameDirectory(rootIdentity, root)) return false
        val expected = parse(encoded) ?: return false
        val current = mutableListOf<Record>()
        runCatching {
            Files.walkFileTree(root.toPath(), object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    return record(dir, attrs)
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    return record(file, attrs)
                }

                private fun record(path: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (path == root.toPath()) return FileVisitResult.CONTINUE
                    if (attrs.isSymbolicLink || (!attrs.isRegularFile && !attrs.isDirectory)) {
                        throw IOException("Unexpected source entry")
                    }
                    if (current.size >= MAX_DESCENDANTS) throw IOException("Cleanup inventory too large")
                    val relative = root.toPath().relativize(path).joinToString("/") { it.toString() }
                    current += Record(relative, "", attrs.isDirectory)
                    return FileVisitResult.CONTINUE
                }
            })
        }.onFailure { return false }
        // A previous attempt may already have removed any recorded entry. It may
        // not make progress if even one current entry was not in the inventory.
        if (current.any { it.relative !in expected.keys }) return false

        // Deepest paths are removed first; every directory is therefore empty
        // before its own non-recursive delete, even after an earlier interruption.
        expected.values.sortedByDescending(Record::relative).forEach { record ->
            val file = safeChild(root, record.relative) ?: return false
            if (!Files.exists(file.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) return@forEach
            val unchanged = if (record.directory) {
                file.isDirectory && sameDirectory(record.identity, file)
            } else {
                file.isFile && identityMatches(file, record.identity, expectedDirectory = false)
            }
            if (!unchanged) return false
            runCatching { deleteEntry(file.toPath()) }.onFailure { return false }
        }
        return runCatching {
            // Non-recursive deletion fails safely if a child appeared concurrently.
            Files.deleteIfExists(root.toPath())
            true
        }.getOrDefault(false)
    }

    private fun parse(encoded: String?): Map<String, Record>? {
        if (encoded == null) return null
        val lines = encoded.lines()
        if (lines.firstOrNull() != VERSION || lines.size > MAX_DESCENDANTS + 2) return null
        val records = lines.drop(1).filter(String::isNotEmpty).map { line ->
            val fields = line.split('\t')
            if (fields.size != 3 || (fields[1] != "D" && fields[1] != "F")) return null
            val relative = decode(fields[0]) ?: return null
            val path = runCatching { Path.of(relative) }.getOrNull() ?: return null
            if (path.isAbsolute || path.nameCount == 0 || path.any { it.toString() == ".." || it.toString() == "." }) {
                return null
            }
            Record(relative, fields[2], fields[1] == "D")
        }
        if (records.map(Record::relative).toSet().size != records.size) return null
        return records.associateBy(Record::relative)
    }

    private fun safeChild(root: File, relative: String): File? {
        val child = File(root, relative)
        return child.takeIf { it.parentFile != null && child.canonicalFile.toPath().startsWith(root.canonicalFile.toPath()) }
    }

    private fun sameDirectory(expected: String, actual: File): Boolean {
        if (expected.substringAfterLast('|').trim() != "false") return false
        val key = expected.substringBefore('|').trim().takeUnless { it.isEmpty() || it == "null" } ?: return false
        return stableDirectoryKey(actual) == key
    }

    private fun stableDirectoryKey(file: File): String? = runCatching {
        val attributes = Files.readAttributes(
            file.toPath(), BasicFileAttributes::class.java, java.nio.file.LinkOption.NOFOLLOW_LINKS,
        )
        attributes.fileKey()?.toString()?.takeUnless { !attributes.isDirectory || it == "null" || it.isEmpty() }
    }.getOrNull()

    private fun encode(value: String) = encoder.encodeToString(value.toByteArray(Charsets.UTF_8))
    private fun decode(value: String): String? = runCatching {
        String(decoder.decode(value), Charsets.UTF_8)
    }.getOrNull()?.takeIf { encode(it) == value }
}
