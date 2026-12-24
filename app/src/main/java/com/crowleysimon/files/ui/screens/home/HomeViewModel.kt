package com.crowleysimon.files.ui.screens.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.data.SelectionStore
import com.crowleysimon.files.data.SettingsStore
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.PickerMimeFilter
import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.domain.RecentFile
import com.crowleysimon.files.domain.RecentGroup
import com.crowleysimon.files.domain.RecentGroups
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.domain.StorageShortcut
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class HomeTab { RECENT, FILES }
sealed interface HomeEvent {
    data class OpenFile(val path: String) : HomeEvent
    data class Deliver(val paths: List<String>) : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: FileRepository,
    private val settingsStore: SettingsStore,
    private val clock: Clock,
    private val savedStateHandle: SavedStateHandle,
    private val selections: SelectionStore? = null,
) : ViewModel() {
    private val selectionId = savedStateHandle[KEY_SELECTION_ID] ?: UUID.randomUUID().toString().also {
        savedStateHandle[KEY_SELECTION_ID] = it
    }
    private val restoredTab = savedStateHandle.get<String>(KEY_TAB)
        ?.let { tab -> HomeTab.entries.firstOrNull { it.name == tab } } ?: HomeTab.RECENT
    private val _tab = MutableStateFlow(restoredTab)
    val tab: StateFlow<HomeTab> = _tab.asStateFlow()
    private val _folderPath = MutableStateFlow(savedStateHandle.get<String>(KEY_FOLDER))
    val folderPath: StateFlow<String?> = _folderPath.asStateFlow()
    private val _recent = MutableStateFlow<List<RecentGroup>>(emptyList())
    val recent: StateFlow<List<RecentGroup>> = _recent.asStateFlow()
    private val _folder = MutableStateFlow<List<FileEntry>>(emptyList())
    val folder: StateFlow<List<FileEntry>> = _folder.asStateFlow()
    private val _roots = MutableStateFlow<List<StorageRoot>>(emptyList())
    val roots: StateFlow<List<StorageRoot>> = _roots.asStateFlow()
    private val _shortcuts = MutableStateFlow<List<StorageShortcut>>(emptyList())
    val shortcuts: StateFlow<List<StorageShortcut>> = _shortcuts.asStateFlow()
    private val _selection = MutableStateFlow<Set<String>>(emptySet())
    val selection: StateFlow<Set<String>> = _selection.asStateFlow()
    private val _selectionMode = MutableStateFlow(savedStateHandle[KEY_SELECTION_MODE] ?: false)
    val selectionMode: StateFlow<Boolean> = _selectionMode.asStateFlow()
    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()
    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private val _error = MutableStateFlow<ListingError?>(null)
    val error: StateFlow<ListingError?> = _error.asStateFlow()
    private val _picker = MutableStateFlow(PickerRequest())
    val picker: StateFlow<PickerRequest> = _picker.asStateFlow()
    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()
    private var generation = 0L

    init {
        viewModelScope.launch {
            _selection.value = selections?.read(selectionId)?.toSet().orEmpty()
            if (_selection.value.isEmpty()) _selectionMode.value = false
        }
        refresh()
    }

    fun configure(picker: PickerRequest) { _picker.value = picker; refresh() }
    fun selectTab(tab: HomeTab) { _tab.value = tab; persistPlace(); refresh() }
    fun openFolder(path: String) {
        _tab.value = HomeTab.FILES; _folderPath.value = path; persistPlace(); clearSelection(); refresh()
    }
    fun goUp(): Boolean {
        val current = _folderPath.value ?: return false
        _folderPath.value = if (_roots.value.isEmpty() || _roots.value.any { it.path == current }) null
        else File(current).parentFile?.absolutePath
        persistPlace(); clearSelection(); refresh(); return true
    }
    fun back(): Boolean {
        if (_selectionMode.value) { clearSelection(); return true }
        if (_tab.value == HomeTab.FILES && _folderPath.value != null) return goUp()
        if (_tab.value == HomeTab.FILES) { selectTab(HomeTab.RECENT); return true }
        return false
    }
    fun open(entry: FileEntry) { if (entry.isDirectory) openFolder(entry.path) else openFile(entry.path) }
    fun open(file: RecentFile) = openFile(file.path)

    private fun openFile(path: String) {
        if (_picker.value.isPicker && _picker.value.allowMultiple) { enterSelection(path); return }
        viewModelScope.launch {
            repository.recordOpen(listOf(path))
            _events.emit(if (_picker.value.isPicker) HomeEvent.Deliver(listOf(path)) else HomeEvent.OpenFile(path))
            if (!_picker.value.isPicker) refresh()
        }
    }
    fun enterSelection(path: String) {
        if (isRootPath(path) || (_picker.value.isPicker && isKnownDirectory(path))) return
        _selectionMode.value = true; toggleSelection(path)
    }
    fun toggleSelection(path: String) {
        if (isRootPath(path) || (_picker.value.isPicker && isKnownDirectory(path))) return
        val current = _selection.value
        if (path !in current && current.size >= MAX_SELECTION) {
            _status.value = "Selection limit reached (${MAX_SELECTION})."
            return
        }
        _selection.value = if (path in current) current - path else current + path
        if (_selection.value.isEmpty()) _selectionMode.value = false
        persistSelection()
    }
    fun selectAll(entries: List<FileEntry>) = selectAll(entries.filter {
        !it.isDirectory || !_picker.value.isPicker
    }.map { it.path })
    fun selectAll(paths: Collection<String>) {
        val selected = paths.take(MAX_SELECTION)
        _selection.value = selected.toSet()
        _selectionMode.value = _selection.value.isNotEmpty()
        if (paths.size > selected.size) _status.value = "Only ${MAX_SELECTION} items can be selected."
        persistSelection()
    }
    fun selectAllVisible() = selectAll(when (_tab.value) {
        HomeTab.RECENT -> _recent.value.flatMap { group -> group.files.map { it.path } }
        HomeTab.FILES -> _folder.value.filter { !_picker.value.isPicker || !it.isDirectory }.map { it.path }
    })
    fun clearSelection() { _selection.value = emptySet(); _selectionMode.value = false; persistSelection() }
    fun deliverSelection() = deliver(_selection.value.toList())
    fun deliver(paths: List<String>) {
        if (paths.isEmpty()) return
        viewModelScope.launch { repository.recordOpen(paths); _events.emit(HomeEvent.Deliver(paths)) }
    }
    fun recordOpen(paths: List<String>) {
        viewModelScope.launch { repository.recordOpen(paths); if (_tab.value == HomeTab.RECENT) refresh() }
    }

    fun refresh() {
        viewModelScope.launch {
            val requested = ++generation
            _loading.value = true
            _error.value = null
            val tab = _tab.value
            val path = _folderPath.value
            val picker = _picker.value
            val settings = settingsStore.settings.first()
            var error: ListingError? = null
            try {
                val roots = repository.roots()
                val shortcuts = roots.flatMap { repository.shortcuts(it) }
                val recent = if (tab == HomeTab.RECENT) RecentGroups.byDay(repository.recents(
                    limit = 200, mimeFilter = picker.takeIf { it.isPicker }?.mimeTypes), clock) else _recent.value
                val folder = when {
                    tab != HomeTab.FILES || path == null -> _folder.value
                    else -> {
                        val listing = repository.list(path, settings.sortMode, settings.sortAscending, settings.showHidden)
                        error = listing.error
                        listing.entries.filter {
                            !picker.isPicker || it.isDirectory || PickerMimeFilter.matches(it.mimeType, picker.mimeTypes)
                        }
                    }
                }
                // Publish one coherent response; a late response cannot alter roots,
                // shortcuts, content, errors or loading for a newer request.
                if (generation == requested) {
                    _roots.value = roots
                    _shortcuts.value = shortcuts
                    _recent.value = recent
                    _error.value = error
                    _folder.value = folder
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                if (generation == requested) {
                    _roots.value = emptyList(); _shortcuts.value = emptyList()
                    if (tab == HomeTab.FILES) _folder.value = emptyList() else _recent.value = emptyList()
                    _error.value = ListingError.Unavailable
                }
            } finally { if (generation == requested) _loading.value = false }
        }
    }

    fun setStatus(message: String?) { _status.value = message }
    fun isRootPath(path: String?): Boolean = path != null && _roots.value.any { it.path == path }
    private fun isKnownDirectory(path: String) =
        _roots.value.any { it.path == path } || _folder.value.any { it.path == path && it.isDirectory }
    private fun persistPlace() { savedStateHandle[KEY_TAB] = _tab.value.name; savedStateHandle[KEY_FOLDER] = _folderPath.value }
    private fun persistSelection() {
        val snapshot = _selection.value.toList()
        savedStateHandle[KEY_SELECTION_ID] = selectionId
        savedStateHandle[KEY_SELECTION_MODE] = _selectionMode.value
        viewModelScope.launch { selections?.write(selectionId, snapshot) }
    }
    private companion object {
        const val MAX_SELECTION = 10_000
        const val KEY_TAB = "home.tab"
        const val KEY_FOLDER = "home.folder"
        const val KEY_SELECTION_ID = "home.selectionId"
        const val KEY_SELECTION_MODE = "home.selectionMode"
    }
}
