package com.crowleysimon.files.ui.screens.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.data.ListingException
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.data.SettingsStore
import com.crowleysimon.files.domain.FileEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: FileRepository,
    private val settingsStore: SettingsStore,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val _query = MutableStateFlow(savedStateHandle.get<String>(KEY_QUERY).orEmpty())
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<List<FileEntry>>(emptyList())
    val results: StateFlow<List<FileEntry>> = _results.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()
    private val _error = MutableStateFlow<ListingError?>(null)
    val error: StateFlow<ListingError?> = _error.asStateFlow()
    private val _truncated = MutableStateFlow(false)
    val truncated: StateFlow<Boolean> = _truncated.asStateFlow()

    private val _scopePath = MutableStateFlow(savedStateHandle.get<String>(KEY_SCOPE))
    val scopePath: StateFlow<String?> = _scopePath.asStateFlow()

    private var mimeFilter: List<String> = listOf("*/*")
    private var job: Job? = null

    fun configure(scopePath: String?, mimeFilter: List<String>) {
        _scopePath.value = scopePath
        savedStateHandle[KEY_SCOPE] = scopePath
        this.mimeFilter = mimeFilter.ifEmpty { listOf("*/*") }
        if (_query.value.isNotBlank()) runSearch()
    }

    fun setQuery(query: String) {
        _query.value = query
        savedStateHandle[KEY_QUERY] = query
    }

    /** Called only when the Search route is popped, so a fresh screen starts empty. */
    fun reset() {
        job?.cancel()
        job = null
        _query.value = ""
        _results.value = emptyList()
        _searching.value = false
        _scopePath.value = null
        _error.value = null
        _truncated.value = false
        mimeFilter = listOf("*/*")
        savedStateHandle[KEY_QUERY] = ""
        savedStateHandle.remove<String>(KEY_SCOPE)
    }

    fun runSearch() {
        job?.cancel()
        val needle = _query.value.trim()
        if (needle.isEmpty()) {
            _results.value = emptyList()
            _truncated.value = false
            _error.value = null
            _searching.value = false
            return
        }
        job = viewModelScope.launch {
            _searching.value = true
            _error.value = null
            _truncated.value = false
            try {
                val settings = settingsStore.settings.first()
                val result = repository.search(needle, _scopePath.value, mimeFilter, settings.showHidden, 200)
                _results.value = result.items
                _truncated.value = result.truncated
                _error.value = result.error
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: ListingException) {
                _results.value = emptyList()
                _error.value = error.reason
            }
            _searching.value = false
        }
    }

    private companion object {
        const val KEY_QUERY = "search.query"
        const val KEY_SCOPE = "search.scope"
    }
}
