package com.crowleysimon.files.ui.screens.destination

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.data.ListingResult
import com.crowleysimon.files.data.StorageRootPolicy
import com.crowleysimon.files.data.toError
import com.crowleysimon.files.data.SelectionStore
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.SortMode
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DestinationViewModel @Inject constructor(
    private val repository: FileRepository,
    private val rootPolicy: StorageRootPolicy,
    private val selections: SelectionStore? = null,
) : ViewModel() {
    private var loadDirectory: suspend (String) -> ListingResult = { path ->
        repository.list(path, SortMode.NAME, ascending = true, showHidden = false)
    }

    internal constructor(
        repository: FileRepository,
        rootPolicy: StorageRootPolicy,
        loadDirectory: suspend (String) -> ListingResult,
    ) : this(repository, rootPolicy) {
        this.loadDirectory = loadDirectory
    }
    private data class Request(val sources: List<String>, val path: String)
    private data class Snapshot(val current: String, val folders: List<FileEntry>, val error: FileOpError?,
        val listingError: ListingError? = null)
    // Replay the request even when its path is unchanged: refresh and newly
    // available roots must trigger a real read rather than StateFlow de-dupe it.
    private val requests = MutableSharedFlow<Request>(replay = 1)
    private val _currentPath = MutableStateFlow("")
    val currentPath: StateFlow<String> = _currentPath.asStateFlow()
    private val _folders = MutableStateFlow<List<FileEntry>>(emptyList())
    val folders: StateFlow<List<FileEntry>> = _folders.asStateFlow()
    private val _refused = MutableStateFlow(false)
    val refused: StateFlow<Boolean> = _refused.asStateFlow()
    private val _sources = MutableStateFlow<List<String>>(emptyList())
    private val _error = MutableStateFlow<FileOpError?>(null)
    val error: StateFlow<FileOpError?> = _error.asStateFlow()
    private val _listingError = MutableStateFlow<ListingError?>(null)
    val listingError: StateFlow<ListingError?> = _listingError.asStateFlow()

    init {
        requests.flatMapLatest { request ->
            flow {
                val snapshot = try {
                    val directory = rootPolicy.contain(File(request.path))
                    if (!directory.isDirectory) Snapshot(directory.path, emptyList(), FileOpError.NOT_FOUND)
                    else {
                        val result = loadDirectory(directory.path)
                        Snapshot(directory.path, result.entries.filter(FileEntry::isDirectory), errorFor(result.error), result.error)
                    }
                } catch (cancelled: CancellationException) { throw cancelled
                } catch (error: Exception) { Snapshot(request.path, emptyList(), error.toError()) }
                emit(Request(request.sources, request.path) to snapshot)
            }
        }.onEach { (request, snapshot) ->
            _sources.value = request.sources
            _currentPath.value = snapshot.current
            _folders.value = snapshot.folders
            _refused.value = snapshot.listingError != null || refusedAt(snapshot.current, request.sources)
            _listingError.value = snapshot.listingError
            _error.value = snapshot.error.takeIf { snapshot.listingError == null }
        }.launchIn(viewModelScope)
    }

    /** [roots] is retained for source compatibility; policy always reads live roots itself. */
    fun initialize(sources: List<String>, startPath: String, roots: List<String> = emptyList()) {
        val requested = try { rootPolicy.contain(File(startPath)).path } catch (_: Exception) {
            runCatching { rootPolicy.requireRoots().first().path }.getOrNull()
        } ?: startPath
        requests.tryEmit(Request(sources.toList(), requested))
        _sources.value = sources.toList()
        _refused.value = refusedAt(requested, sources)
    }

    fun open(path: String) {
        val pathOrNull = runCatching { rootPolicy.contain(File(path)).path }.getOrNull()
        if (pathOrNull == null) {
            _error.value = FileOpError.OUTSIDE_ROOT
            return
        }
        requests.replayCache.lastOrNull()?.let { requests.tryEmit(it.copy(path = pathOrNull)) }
    }

    fun refresh() {
        requests.replayCache.lastOrNull()?.let { requests.tryEmit(it.copy()) }
    }

    fun goUp(): Boolean {
        val current = _currentPath.value
        if (current.isEmpty()) return false
        val parent = runCatching {
            val file = rootPolicy.contain(File(current))
            val roots = rootPolicy.requireRoots()
            if (roots.any { it == file }) return false
            rootPolicy.contain(file.parentFile ?: throw IllegalArgumentException()).path
        }.getOrElse {
            _error.value = FileOpError.OUTSIDE_ROOT
            return false
        }
        requests.replayCache.lastOrNull()?.let { requests.tryEmit(it.copy(path = parent)) } ?: return false
        return true
    }

    fun reportFailure(error: FileOpError) {
        _error.value = error
    }

    fun chooseHere(): Boolean = runCatching {
        if (_listingError.value != null) return false
        val destination = rootPolicy.destination(File(_currentPath.value.ifEmpty { return false }))
        val insideSource = _sources.value.any { source ->
            runCatching { destination.toPath().startsWith(rootPolicy.source(File(source)).toPath()) }.getOrDefault(true)
        }
        _refused.value = insideSource
        destination.isDirectory && !insideSource
    }.getOrElse { _ ->
        _refused.value = true
        false
    }

    private fun refusedAt(path: String, sources: List<String>): Boolean = sources.any { source ->
        runCatching {
            File(path).toPath().startsWith(rootPolicy.source(File(source)).toPath())
        }.getOrDefault(true)
    }

    private fun errorFor(error: ListingError?): FileOpError? = when (error) {
        null -> null
        ListingError.NotDirectory -> FileOpError.NOT_FOUND
        ListingError.Unreadable -> FileOpError.NOT_WRITABLE
        ListingError.Unavailable -> FileOpError.ROOT_UNAVAILABLE
    }
}
