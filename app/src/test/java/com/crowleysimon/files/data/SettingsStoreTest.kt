package com.crowleysimon.files.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.crowleysimon.files.domain.HintBarStyle
import com.crowleysimon.files.domain.SortMode
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: DataStoreSettingsStore

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(temp.root, "files-settings.preferences_pb") },
        )
        store = DataStoreSettingsStore(dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun defaultsMatchTheFamilyContract() = runBlocking {
        val settings = store.settings.first()
        assertEquals(SortMode.NAME, settings.sortMode)
        assertEquals(true, settings.sortAscending)
        assertEquals(false, settings.showHidden)
        assertEquals(HintBarStyle.DEFAULT, settings.hintBarStyle)
    }

    @Test
    fun settersRoundTripAndEmitTheCombinedState() = runBlocking {
        store.setSortMode(SortMode.SIZE)
        store.setSortAscending(false)
        store.setShowHidden(true)
        store.setHintBarStyle(HintBarStyle.COMPACT)

        val settings = store.settings.first()
        assertEquals(SortMode.SIZE, settings.sortMode)
        assertEquals(false, settings.sortAscending)
        assertEquals(true, settings.showHidden)
        assertEquals(HintBarStyle.COMPACT, settings.hintBarStyle)
        assertEquals(SortMode.SIZE, store.sortMode.first())
        assertEquals(HintBarStyle.COMPACT, store.hintBarStyle.first())
    }

    @Test
    fun anInvalidStoredEnumFallsBackToTheDefault() = runBlocking {
        dataStore.edit {
            it[stringPreferencesKey("sort_mode")] = "NOT_A_MODE"
            it[stringPreferencesKey("hint_bar_style")] = "NOT_A_STYLE"
        }
        val settings = store.settings.first()
        assertEquals(SortMode.NAME, settings.sortMode)
        assertEquals(HintBarStyle.DEFAULT, settings.hintBarStyle)
    }
}
