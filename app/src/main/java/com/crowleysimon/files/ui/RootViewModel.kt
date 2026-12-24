package com.crowleysimon.files.ui

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FilesSettings
import com.crowleysimon.files.data.OperationCoordinator
import com.crowleysimon.files.data.SelectionStore
import com.crowleysimon.files.data.SettingsStore
import com.crowleysimon.files.data.StorageAccess
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class RootViewModel @Inject constructor(
    settingsStore: SettingsStore,
    private val storageAccess: StorageAccess,
    internal val selectionStore: SelectionStore,
    internal val operations: OperationCoordinator,
) : ViewModel() {
    val settings: StateFlow<FilesSettings?> = settingsStore.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    private val _hasAccess = MutableStateFlow(storageAccess.hasAccess())
    val hasAccess: StateFlow<Boolean> = _hasAccess.asStateFlow()

    fun refreshAccess() {
        _hasAccess.value = storageAccess.hasAccess()
    }

    fun accessIntent(): Intent = storageAccess.settingsIntent()
}
