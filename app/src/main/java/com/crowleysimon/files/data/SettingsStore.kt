package com.crowleysimon.files.data

import com.crowleysimon.files.domain.HintBarStyle
import com.crowleysimon.files.domain.SortMode
import com.crowleysimon.files.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class FilesSettings(
    val sortMode: SortMode = SortMode.NAME,
    val sortAscending: Boolean = true,
    val showHidden: Boolean = false,
    val hintBarStyle: HintBarStyle = HintBarStyle.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

interface SettingsStore {
    val settings: Flow<FilesSettings>

    val sortMode: Flow<SortMode> get() = settings.map { it.sortMode }
    val sortAscending: Flow<Boolean> get() = settings.map { it.sortAscending }
    val showHidden: Flow<Boolean> get() = settings.map { it.showHidden }
    val hintBarStyle: Flow<HintBarStyle> get() = settings.map { it.hintBarStyle }
    val themeMode: Flow<ThemeMode> get() = settings.map { it.themeMode }

    val themeModeOverride: Flow<ThemeMode?>
    val hintBarStyleOverride: Flow<HintBarStyle?>
    val hasAppearanceOverride: Flow<Boolean>
        get() = combine(themeModeOverride, hintBarStyleOverride) { theme, hint ->
            theme != null || hint != null
        }.distinctUntilChanged()

    suspend fun setSortMode(mode: SortMode)
    suspend fun setSortAscending(ascending: Boolean)
    suspend fun setShowHidden(show: Boolean)
    suspend fun setHintBarStyle(style: HintBarStyle)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun clearAppearanceOverrides()
}
