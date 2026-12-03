package com.crowleysimon.files.ui.screens.destination

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.data.FileOperations
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.data.FileResult
import com.crowleysimon.files.domain.DestinationRules
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.SortMode
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class DestinationViewModel @Inject constructor(
    private val repository: FileRepository,
    private val operations: FileOperations,
) : ViewModel() {
    private val _currentPath = MutableStateFlow("")
    val currentPath: StateFlow<String> = _currentPath.asStateFlow()

    private val _folders = MutableStateFlow<List<FileEntry>>(emptyList())
    val folders: StateFlow<List<FileEntry>> = _folders.asStateFlow()

    private val _refused = MutableStateFlow(false)
    val refused: StateFlow<Boolean> = _refused.asStateFlow()

    private val _error = MutableStateFlow<FileOpError?>(null)
    val error: StateFlow<FileOpError?> = _error.asStateFlow()

    private var sources: List<String> = emptyList()
    private var startPath: String = ""
    private var roots: List<String> = emptyList()

    fun initialize(startPath: String, sources: List<String>, roots: List<String> = emptyList()) {
        this.roots = roots
        if (this.sources != sources) {
            this.startPath = startPath
            this.sources = sources
            load(startPath)
        } else {
            load(_currentPath.value.ifBlank { startPath })
        }
    }

    fun open(path: String) {
        load(path)
    }

    fun goUp(): Boolean {
        val current = _currentPath.value
        if (roots.any { it == current }) return false
        val parent = File(current).parentFile ?: return false
        load(parent.absolutePath)
        return true
    }

    fun chooseHere(): Boolean = !_refused.value

    fun createFolder(name: String) {
        val parent = File(_currentPath.value)
        viewModelScope.launch {
            when (val result = operations.createDirectory(parent, name)) {
                is FileResult.Success -> load(_currentPath.value)
                is FileResult.Failure -> _error.value = result.error
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    private fun load(path: String) {
        _currentPath.value = path
        _error.value = null
        _refused.value = DestinationRules.refuses(sources, path)
        viewModelScope.launch {
            _folders.value = repository
                .list(path, SortMode.NAME, ascending = true, showHidden = false)
                .filter { it.isDirectory }
        }
    }
}
