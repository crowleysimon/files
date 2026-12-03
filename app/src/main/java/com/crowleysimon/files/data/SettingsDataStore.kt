package com.crowleysimon.files.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.crowleysimon.family.ui.prefs.FamilyPreferences
import com.crowleysimon.family.ui.prefs.FamilyPreferencesClient
import com.crowleysimon.files.domain.HintBarStyle
import com.crowleysimon.files.domain.SortMode
import com.crowleysimon.files.domain.ThemeMode
import com.crowleysimon.files.domain.toLocal
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal object SettingsKeys {
    val sortMode = stringPreferencesKey("sort_mode")
    val sortAscending = booleanPreferencesKey("sort_ascending")
    val showHidden = booleanPreferencesKey("show_hidden")
    val hintBarStyle = stringPreferencesKey("hint_bar_style")
    val themeMode = stringPreferencesKey("theme_mode")
}

@Singleton
class DataStoreSettingsStore(
    private val dataStore: DataStore<Preferences>,
    private val familyPreferences: Flow<FamilyPreferences?> = flowOf(null),
) : SettingsStore {
    @Inject
    constructor(
        dataStore: DataStore<Preferences>,
        @ApplicationContext context: Context,
    ) : this(dataStore, FamilyPreferencesClient.observe(context))

    private val safeData: Flow<Preferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }

    override val themeModeOverride: Flow<ThemeMode?> = safeData
        .map { preferences -> enumOrNull<ThemeMode>(preferences[SettingsKeys.themeMode]) }
        .distinctUntilChanged()

    override val hintBarStyleOverride: Flow<HintBarStyle?> = safeData
        .map { preferences -> enumOrNull<HintBarStyle>(preferences[SettingsKeys.hintBarStyle]) }
        .distinctUntilChanged()

    override val settings: Flow<FilesSettings> = combine(safeData, familyPreferences) { preferences, family ->
        FilesSettings(
            sortMode = enumOrNull<SortMode>(preferences[SettingsKeys.sortMode]) ?: SortMode.NAME,
            sortAscending = preferences[SettingsKeys.sortAscending] ?: true,
            showHidden = preferences[SettingsKeys.showHidden] ?: false,
            hintBarStyle = enumOrNull<HintBarStyle>(preferences[SettingsKeys.hintBarStyle])
                ?: family?.hintBarStyle?.toLocal()
                ?: HintBarStyle.DEFAULT,
            themeMode = enumOrNull<ThemeMode>(preferences[SettingsKeys.themeMode])
                ?: family?.themeMode?.toLocal()
                ?: ThemeMode.SYSTEM,
        )
    }.distinctUntilChanged()

    override suspend fun setSortMode(mode: SortMode) {
        dataStore.edit { it[SettingsKeys.sortMode] = mode.name }
    }

    override suspend fun setSortAscending(ascending: Boolean) {
        dataStore.edit { it[SettingsKeys.sortAscending] = ascending }
    }

    override suspend fun setShowHidden(show: Boolean) {
        dataStore.edit { it[SettingsKeys.showHidden] = show }
    }

    override suspend fun setHintBarStyle(style: HintBarStyle) {
        dataStore.edit { it[SettingsKeys.hintBarStyle] = style.name }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[SettingsKeys.themeMode] = mode.name }
    }

    override suspend fun clearAppearanceOverrides() {
        dataStore.edit {
            it.remove(SettingsKeys.themeMode)
            it.remove(SettingsKeys.hintBarStyle)
        }
    }

    private inline fun <reified T : Enum<T>> enumOrNull(value: String?): T? =
        enumValues<T>().firstOrNull { it.name == value }
}
