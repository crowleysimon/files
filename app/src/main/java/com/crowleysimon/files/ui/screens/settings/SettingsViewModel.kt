package com.crowleysimon.files.ui.screens.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FilesSettings
import com.crowleysimon.files.data.SettingsStore
import com.crowleysimon.files.data.StorageAccess
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
    private val storageAccess: StorageAccess,
) : ViewModel() {
    val settings: StateFlow<FilesSettings> = settingsStore.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = FilesSettings(),
    )

    val hasAppearanceOverride: StateFlow<Boolean> = settingsStore.hasAppearanceOverride.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false,
    )

    private val _hasAccess = MutableStateFlow(storageAccess.hasAccess())
    val hasAccess: StateFlow<Boolean> = _hasAccess.asStateFlow()

    fun refreshAccess() {
        _hasAccess.value = storageAccess.hasAccess()
    }

    fun accessIntent(): Intent = storageAccess.settingsIntent()

    fun clearAppearanceOverrides() {
        viewModelScope.launch {
            settingsStore.clearAppearanceOverrides()
        }
    }

    fun cycle(id: SettingsId, forward: Boolean) {
        viewModelScope.launch {
            val current = settingsStore.settings.first()
            when (id) {
                SettingsId.SORT -> settingsStore.setSortMode(
                    if (forward) current.sortMode.next() else current.sortMode.previous(),
                )
                SettingsId.ORDER -> settingsStore.setSortAscending(!current.sortAscending)
                SettingsId.HIDDEN -> settingsStore.setShowHidden(!current.showHidden)
                SettingsId.HINT_BAR -> settingsStore.setHintBarStyle(
                    if (forward) current.hintBarStyle.next() else current.hintBarStyle.previous(),
                )
                SettingsId.THEME -> settingsStore.setThemeMode(
                    if (forward) current.themeMode.next() else current.themeMode.previous(),
                )
                SettingsId.FOLLOW_FAMILY -> settingsStore.clearAppearanceOverrides()
                SettingsId.ACCESS, SettingsId.STORAGE, SettingsId.ABOUT -> Unit
            }
        }
    }
}
