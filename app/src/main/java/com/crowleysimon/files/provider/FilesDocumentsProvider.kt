package com.crowleysimon.files.provider

import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import com.crowleysimon.files.R
import com.crowleysimon.files.data.AndroidStorageLocations
import com.crowleysimon.files.data.StorageLocations
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.FileSort
import com.crowleysimon.files.domain.MimeTypes
import com.crowleysimon.files.domain.PickerMimeFilter
import com.crowleysimon.files.domain.SortMode
import java.io.File
import java.io.FileNotFoundException
import java.util.ArrayDeque

/**
 * Read-only fallback for the system document picker. The custom picker remains
 * the primary route; this provider exists so Files can still be selected as a
 * source when another app insists on DocumentsUI.
 */
class FilesDocumentsProvider : android.provider.DocumentsProvider() {
    internal var locations: StorageLocations? = null

    override fun onCreate(): Boolean {
        if (locations == null) {
            locations = AndroidStorageLocations(requireNotNull(context))
        }
        return true
    }

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val cursor = MatrixCursor(ROOT_PROJECTION)
        // Without all-files access the storage roots are unreadable, so do not
        // advertise them to DocumentsUI or other apps' pickers.
        if (!Environment.isExternalStorageManager()) return cursor
        locations?.roots().orEmpty().forEach { root ->
            val usage = locations?.usage(root)
            cursor.newRow()
                .add(Root.COLUMN_ROOT_ID, DocumentIds.encode(root.path))
                .add(Root.COLUMN_DOCUMENT_ID, DocumentIds.encode(root.path))
                .add(Root.COLUMN_TITLE, root.label)
                .add(Root.COLUMN_SUMMARY, root.path)
                .add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
                .add(
                    Root.COLUMN_FLAGS,
                    Root.FLAG_LOCAL_ONLY or Root.FLAG_SUPPORTS_SEARCH,
                )
                .add(Root.COLUMN_AVAILABLE_BYTES, usage?.freeBytes)
                .add(Root.COLUMN_CAPACITY_BYTES, usage?.totalBytes)
        }
        return cursor
    }

    override fun queryDocument(
        documentId: String,
        projection: Array<out String>?,
    ): Cursor = documentCursor(fileFor(documentId) ?: throw FileNotFoundException(documentId))

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?,
    ): Cursor = documentCursor(childEntries(parentDocumentId))

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        queryArgs: Bundle?,
    ): Cursor {
        val requestedMimeTypes = queryArgs?.getStringArray(DocumentsContract.QUERY_ARG_MIME_TYPES)
            ?: queryArgs?.getStringArray(Intent.EXTRA_MIME_TYPES)
        val entries = childEntries(parentDocumentId)
        val filtered = if (requestedMimeTypes.isNullOrEmpty()) {
            entries
        } else {
            entries.filter { entry ->
                entry.isDirectory ||
                    PickerMimeFilter.matches(entry.mimeType, requestedMimeTypes.toList())
            }
        }
        return documentCursor(filtered)
    }

    private fun childEntries(parentDocumentId: String): List<FileEntry> {
        val parent = fileFor(parentDocumentId) ?: throw FileNotFoundException(parentDocumentId)
        if (!parent.isDirectory) throw FileNotFoundException(parentDocumentId)
        val entries = (parent.listFiles()
            ?: throw FileNotFoundException(parent.path))
            .filterNot { it.isHidden }
            .map(::entryFor)
        return FileSort.entries(entries, SortMode.NAME, ascending = true, showHidden = true)
    }

    override fun querySearchDocuments(
        rootId: String,
        query: String,
        projection: Array<out String>?,
    ): Cursor = search(rootId, query) { false }

    override fun querySearchDocuments(
        rootId: String,
        query: String,
        projection: Array<out String>?,
        cancellationSignal: CancellationSignal?,
    ): Cursor = search(rootId, query) { cancellationSignal?.isCanceled == true }

    private fun search(rootId: String, query: String, cancelled: () -> Boolean): Cursor {
        val root = fileFor(rootId) ?: throw FileNotFoundException(rootId)
        val needle = query.trim()
        if (needle.isEmpty()) return MatrixCursor(DOCUMENT_PROJECTION)
        val result = kotlinx.coroutines.runBlocking {
            com.crowleysimon.files.data.Traversal.search(root, needle, SEARCH_LIMIT, SEARCH_VISIT_LIMIT,
                SEARCH_DEPTH, false, { child -> child.takeIf(::isAllowed) }, cancelled)
        }
        val ordered = FileSort.entries(result.files.map(::entryFor), SortMode.NAME, true, false)
        return documentCursor(ordered).also { cursor ->
            if (result.truncated) cursor.extras = Bundle().apply { putBoolean("files:truncated", true) }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?,
    ): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Files is read-only")
        val file = fileFor(documentId) ?: throw FileNotFoundException(documentId)
        if (file.isDirectory) throw FileNotFoundException(documentId)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getDocumentType(documentId: String): String {
        val file = fileFor(documentId) ?: throw FileNotFoundException(documentId)
        return if (file.isDirectory) MimeTypes.DIRECTORY else MimeTypes.forName(file.name)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        val parent = fileFor(parentDocumentId) ?: return false
        val child = fileFor(documentId) ?: return false
        val parentPath = parent.canonicalPath + File.separator
        return child.canonicalPath.startsWith(parentPath)
    }

    private fun fileFor(documentId: String): File? {
        val path = DocumentIds.decode(documentId) ?: return null
        val file = File(path)
        return file.takeIf(::isAllowed)
    }

    private fun isAllowed(file: File): Boolean {
        val path = try {
            file.canonicalPath
        } catch (_: Exception) {
            return false
        }
        val roots = locations?.roots().orEmpty()
        return roots.any { root ->
            val rootPath = try {
                File(root.path).canonicalPath
            } catch (_: Exception) {
                return@any false
            }
            path == rootPath || path.startsWith(rootPath + File.separator)
        }
    }

    private fun documentCursor(file: File): Cursor {
        val cursor = MatrixCursor(DOCUMENT_PROJECTION)
        addDocument(cursor, entryFor(file))
        return cursor
    }

    private fun documentCursor(entries: List<FileEntry>): Cursor {
        val cursor = MatrixCursor(DOCUMENT_PROJECTION)
        entries.forEach { addDocument(cursor, it) }
        return cursor
    }

    private fun addDocument(cursor: MatrixCursor, entry: FileEntry) {
        cursor.newRow()
            .add(Document.COLUMN_DOCUMENT_ID, DocumentIds.encode(entry.path))
            .add(Document.COLUMN_DISPLAY_NAME, entry.name)
            .add(Document.COLUMN_MIME_TYPE, entry.mimeType)
            .add(Document.COLUMN_SIZE, if (entry.isDirectory) 0L else entry.size)
            .add(Document.COLUMN_LAST_MODIFIED, entry.modifiedAt)
            .add(
                Document.COLUMN_FLAGS,
                if (entry.isDirectory) Document.FLAG_DIR_PREFERS_GRID else 0,
            )
    }

    private fun entryFor(file: File): FileEntry {
        val modified = file.lastModified()
        return FileEntry(
            path = file.absolutePath,
            name = file.name,
            isDirectory = file.isDirectory,
            size = if (file.isDirectory) 0L else file.length(),
            modifiedAt = modified,
            addedAt = modified,
            mimeType = if (file.isDirectory) MimeTypes.DIRECTORY else MimeTypes.forName(file.name),
            isHidden = file.isHidden,
        )
    }

    companion object {
        private const val SEARCH_DEPTH = 6
        private const val SEARCH_LIMIT = 200
        private const val SEARCH_VISIT_LIMIT = SEARCH_LIMIT * 20

        private val ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY,
            Root.COLUMN_ICON,
            Root.COLUMN_FLAGS,
            Root.COLUMN_AVAILABLE_BYTES,
            Root.COLUMN_CAPACITY_BYTES,
        )

        private val DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
        )
    }
}
