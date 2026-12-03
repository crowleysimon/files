package com.crowleysimon.files.testing

import com.crowleysimon.files.data.FilesSettings
import com.crowleysimon.files.data.SettingsStore
import com.crowleysimon.files.domain.HintBarStyle
import com.crowleysimon.files.domain.SortMode
import com.crowleysimon.files.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsStore(initial: FilesSettings = FilesSettings()) : SettingsStore {
    private val state = MutableStateFlow(initial)
    private val _themeModeOverride = MutableStateFlow<ThemeMode?>(null)
    private val _hintBarStyleOverride = MutableStateFlow<HintBarStyle?>(null)

    override val settings: StateFlow<FilesSettings> = state.asStateFlow()
    override val themeModeOverride: StateFlow<ThemeMode?> = _themeModeOverride.asStateFlow()
    override val hintBarStyleOverride: StateFlow<HintBarStyle?> = _hintBarStyleOverride.asStateFlow()

    fun set(value: FilesSettings) {
        state.value = value
    }

    override suspend fun setSortMode(mode: SortMode) {
        state.update { it.copy(sortMode = mode) }
    }

    override suspend fun setSortAscending(ascending: Boolean) {
        state.update { it.copy(sortAscending = ascending) }
    }

    override suspend fun setShowHidden(show: Boolean) {
        state.update { it.copy(showHidden = show) }
    }

    override suspend fun setHintBarStyle(style: HintBarStyle) {
        _hintBarStyleOverride.value = style
        state.update { it.copy(hintBarStyle = style) }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        _themeModeOverride.value = mode
        state.update { it.copy(themeMode = mode) }
    }

    override suspend fun clearAppearanceOverrides() {
        _themeModeOverride.value = null
        _hintBarStyleOverride.value = null
        state.update { it.copy(themeMode = ThemeMode.SYSTEM, hintBarStyle = HintBarStyle.DEFAULT) }
    }
}
