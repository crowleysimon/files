package com.crowleysimon.files.ui.screens.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.domain.PickerMimeFilter
import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.data.SettingsStore
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.RecentFile
import com.crowleysimon.files.domain.RecentGroup
import com.crowleysimon.files.domain.RecentGroups
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.domain.StorageShortcut
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class HomeTab {
    RECENT,
    FILES,
}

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
) : ViewModel() {
    private val restoredSelection = savedStateHandle
        .get<ArrayList<String>>(KEY_SELECTION)
        ?.toSet()
        .orEmpty()
    private val restoredTab = savedStateHandle
        .get<String>(KEY_TAB)
        ?.let { tab -> HomeTab.entries.firstOrNull { it.name == tab } }
        ?: HomeTab.RECENT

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

    private val _selection = MutableStateFlow(restoredSelection)
    val selection: StateFlow<Set<String>> = _selection.asStateFlow()

    private val _selectionMode = MutableStateFlow(
        savedStateHandle.get<Boolean>(KEY_SELECTION_MODE) ?: restoredSelection.isNotEmpty(),
    )
    val selectionMode: StateFlow<Boolean> = _selectionMode.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _picker = MutableStateFlow(PickerRequest())
    val picker: StateFlow<PickerRequest> = _picker.asStateFlow()

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    init {
        refresh()
    }

    fun configure(picker: PickerRequest) {
        _picker.value = picker
        refresh()
    }

    fun selectTab(tab: HomeTab) {
        _tab.value = tab
        persistPlace()
        refresh()
    }

    fun openFolder(path: String) {
        _tab.value = HomeTab.FILES
        _folderPath.value = path
        persistPlace()
        clearSelection()
        refresh()
    }

    fun goUp(): Boolean {
        val current = _folderPath.value ?: return false
        _folderPath.value = if (_roots.value.any { it.path == current }) {
            null
        } else {
            File(current).parentFile?.absolutePath
        }
        persistPlace()
        clearSelection()
        refresh()
        return true
    }

    fun back(): Boolean {
        if (_selectionMode.value) {
            clearSelection()
            return true
        }
        if (_tab.value == HomeTab.FILES && _folderPath.value != null) return goUp()
        if (_tab.value == HomeTab.FILES) {
            selectTab(HomeTab.RECENT)
            return true
        }
        return false
    }

    fun open(entry: FileEntry) {
        if (entry.isDirectory) {
            openFolder(entry.path)
        } else {
            openFile(entry.path)
        }
    }

    fun open(file: RecentFile) {
        openFile(file.path)
    }

    private fun openFile(path: String) {
        if (_picker.value.isPicker) {
            if (_picker.value.allowMultiple) {
                enterSelection(path)
            } else {
                viewModelScope.launch {
                    repository.recordOpen(listOf(path))
                    _events.emit(HomeEvent.Deliver(listOf(path)))
                }
            }
        } else {
            viewModelScope.launch {
                repository.recordOpen(listOf(path))
                _events.emit(HomeEvent.OpenFile(path))
                refresh()
            }
        }
    }

    fun enterSelection(path: String) {
        if (isRootPath(path)) return
        if (_picker.value.isPicker && isKnownDirectory(path)) return
        _selectionMode.value = true
        toggleSelection(path)
    }

    fun toggleSelection(path: String) {
        // A storage root is a navigation anchor, never a movable/deletable item.
        if (isRootPath(path)) return
        if (_picker.value.isPicker && isKnownDirectory(path)) return
        val current = _selection.value
        _selection.value = if (path in current) current - path else current + path
        if (_selection.value.isEmpty()) _selectionMode.value = false
        persistSelection()
    }

    fun selectAll(entries: List<FileEntry>) {
        val paths = entries
            .filter { !it.isDirectory || !_picker.value.isPicker }
            .map { it.path }
        _selection.value = paths.toSet()
        _selectionMode.value = paths.isNotEmpty()
        persistSelection()
    }

    fun selectAll(paths: Collection<String>) {
        _selection.value = paths.toSet()
        _selectionMode.value = paths.isNotEmpty()
        persistSelection()
    }

    fun selectAllVisible() {
        val paths = when (_tab.value) {
            HomeTab.RECENT -> _recent.value.flatMap { group -> group.files.map { it.path } }
            HomeTab.FILES -> _folder.value
                .filter { !_picker.value.isPicker || !it.isDirectory }
                .map { it.path }
        }
        selectAll(paths)
    }

    fun clearSelection() {
        _selection.value = emptySet()
        _selectionMode.value = false
        persistSelection()
    }

    fun deliverSelection() {
        deliver(_selection.value.toList())
    }

    fun deliver(paths: List<String>) {
        if (paths.isEmpty()) return
        viewModelScope.launch {
            repository.recordOpen(paths)
            _events.emit(HomeEvent.Deliver(paths))
        }
    }

    fun recordOpen(paths: List<String>) {
        viewModelScope.launch {
            repository.recordOpen(paths)
            if (_tab.value == HomeTab.RECENT) refresh()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _loading.value = true
            val settings = settingsStore.settings.first()
            val roots = repository.roots()
            _roots.value = roots
            val shortcuts = mutableListOf<StorageShortcut>()
            roots.forEach { shortcuts += repository.shortcuts(it) }
            _shortcuts.value = shortcuts
            when (_tab.value) {
                HomeTab.RECENT -> {
                    val filter = _picker.value.takeIf { it.isPicker }?.mimeTypes
                    _recent.value = RecentGroups.byDay(
                        repository.recents(limit = 200, mimeFilter = filter),
                        clock,
                    )
                }
                HomeTab.FILES -> {
                    val path = _folderPath.value
                    _folder.value = if (path == null) {
                        emptyList()
                    } else {
                        val entries = repository.list(
                            path,
                            settings.sortMode,
                            settings.sortAscending,
                            settings.showHidden,
                        )
                        if (_picker.value.isPicker) {
                            entries.filter {
                                it.isDirectory || PickerMimeFilter.matches(it.mimeType, _picker.value.mimeTypes)
                            }
                        } else {
                            entries
                        }
                    }
                }
            }
            _loading.value = false
        }
    }

    fun setStatus(message: String?) {
        _status.value = message
    }

    fun isRootPath(path: String?): Boolean = path != null && _roots.value.any { it.path == path }

    private fun isKnownDirectory(path: String): Boolean =
        _roots.value.any { it.path == path } ||
            _folder.value.any { it.path == path && it.isDirectory }

    private fun persistPlace() {
        savedStateHandle[KEY_TAB] = _tab.value.name
        savedStateHandle[KEY_FOLDER] = _folderPath.value
    }

    private fun persistSelection() {
        savedStateHandle[KEY_SELECTION] = ArrayList(_selection.value)
        savedStateHandle[KEY_SELECTION_MODE] = _selectionMode.value
    }

    private companion object {
        const val KEY_TAB = "home.tab"
        const val KEY_FOLDER = "home.folder"
        const val KEY_SELECTION = "home.selection"
        const val KEY_SELECTION_MODE = "home.selectionMode"
    }
}
