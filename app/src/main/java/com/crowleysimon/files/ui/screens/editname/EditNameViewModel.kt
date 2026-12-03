package com.crowleysimon.files.ui.screens.editname

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.data.FileOperations
import com.crowleysimon.files.data.FileResult
import com.crowleysimon.files.data.RecentOpensRepository
import com.crowleysimon.files.domain.NameError
import com.crowleysimon.files.domain.NameRules
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface EditNameEvent {
    data class Saved(val path: String) : EditNameEvent
}

@HiltViewModel
class EditNameViewModel @Inject constructor(
    private val operations: FileOperations,
    private val recentOpens: RecentOpensRepository,
) : ViewModel() {
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _nameError = MutableStateFlow<NameError?>(null)
    val nameError: StateFlow<NameError?> = _nameError.asStateFlow()

    private val _failure = MutableStateFlow<FileOpError?>(null)
    val failure: StateFlow<FileOpError?> = _failure.asStateFlow()

    private val _events = MutableSharedFlow<EditNameEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<EditNameEvent> = _events.asSharedFlow()

    fun save(
        parentPath: String,
        currentName: String?,
        isDirectory: Boolean,
        name: String,
    ) {
        if (_saving.value) return
        val trimmed = name.trim()
        val error = NameRules.validate(trimmed, originalName = currentName)
        if (error != null) {
            _nameError.value = error
            _failure.value = null
            return
        }
        _saving.value = true
        _nameError.value = null
        _failure.value = null
        viewModelScope.launch {
            val parent = File(parentPath)
            val result = if (currentName == null) {
                if (!isDirectory) {
                    _failure.value = FileOpError.INVALID_TARGET
                    _saving.value = false
                    return@launch
                }
                operations.createDirectory(parent, trimmed)
            } else {
                operations.rename(File(parent, currentName), trimmed)
            }
            when (result) {
                is FileResult.Success -> {
                    if (currentName != null) {
                        if (isDirectory) {
                            recentOpens.move(File(parent, currentName).path, result.file.path)
                        } else {
                            recentOpens.rename(File(parent, currentName).path, result.file.path)
                        }
                    }
                    _saving.value = false
                    _events.emit(EditNameEvent.Saved(result.file.path))
                }
                is FileResult.Failure -> {
                    _failure.value = result.error
                    _saving.value = false
                }
            }
        }
    }
}
