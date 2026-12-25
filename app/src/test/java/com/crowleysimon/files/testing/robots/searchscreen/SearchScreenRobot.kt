package com.crowleysimon.files.testing.robots.searchscreen

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.testing.robots.ComposeRobot
import com.crowleysimon.files.ui.screens.search.SearchScreen
import com.crowleysimon.files.ui.theme.FilesTheme
import org.junit.Assert.assertEquals

/** Isolated Search composition with native key, activity Back, and IME-insets mechanics. */
class SearchScreenRobot : ComposeRobot<
    AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>
>(createAndroidComposeRule<ComponentActivity>()) {
    private var query by mutableStateOf("")
    private var queryIsEditable = false
    private var submitted = 0
    private var backed = 0

    val result = FileEntry(
        path = "/storage/note.txt",
        name = "note.txt",
        isDirectory = false,
        size = 12,
        modifiedAt = 0,
        addedAt = 0,
        mimeType = "text/plain",
        isHidden = false,
    )

    fun renderStatic(
        query: String,
        results: List<FileEntry>,
        error: ListingError? = null,
        truncated: Boolean = false,
    ) {
        render(
            initialQuery = query,
            results = results,
            queryIsEditable = false,
            withBackHandler = false,
            error = error,
            truncated = truncated,
        )
    }

    fun renderEditable(
        initialQuery: String,
        withBackHandler: Boolean = false,
    ) {
        render(
            initialQuery = initialQuery,
            results = emptyList(),
            queryIsEditable = true,
            withBackHandler = withBackHandler,
            error = null,
            truncated = false,
        )
    }

    private fun render(
        initialQuery: String,
        results: List<FileEntry>,
        queryIsEditable: Boolean,
        withBackHandler: Boolean,
        error: ListingError?,
        truncated: Boolean,
    ) {
        query = initialQuery
        this.queryIsEditable = queryIsEditable
        setContent {
            FilesTheme {
                SearchScreen(
                    query = if (this@SearchScreenRobot.queryIsEditable) query else initialQuery,
                    results = results,
                    searching = false,
                    scopePath = null,
                    onQueryChange = { if (this@SearchScreenRobot.queryIsEditable) query = it },
                    onSubmit = { submitted++ },
                    onOpenResult = {},
                    onActions = {},
                    onBack = if (withBackHandler) ({ backed++ }) else null,
                    error = error,
                    truncated = truncated,
                )
            }
        }
    }

    fun enterHardwareDigitTwo() = pressKey(Key.Two, SEARCH_FIELD)

    fun focusSearchField() = focusTag(SEARCH_FIELD)

    fun moveDownToResults() = pressKey(Key.DirectionDown, SEARCH_FIELD)

    fun moveUpToSearchField() = pressKey(Key.DirectionUp, SEARCH_RESULTS)

    fun assertSearchFieldFocused() = assertTagFocused(SEARCH_FIELD)

    fun assertResultsFocused() = assertTagFocused(SEARCH_RESULTS)

    fun clickBackHint() = clickTag("hint-Back")

    fun clickResultsHint() = clickTag("hint-▼")

    fun clearQuery() {
        runOnUiThread { query = "" }
    }

    fun assertQuery(expected: String) {
        runOnIdle { assertEquals(expected, query) }
    }

    fun assertSubmitted(expected: Int) {
        runOnIdle { assertEquals(expected, submitted) }
    }

    fun assertBacked(expected: Int) {
        runOnIdle { assertEquals(expected, backed) }
    }

    fun pressHardwareBack() {
        runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        waitForIdle()
    }

    // Robolectric cannot exercise the IME, so drive the same WindowInsets state Compose reads.
    fun setImeVisible(visible: Boolean) {
        val view = composeRule.onRoot().fetchSemanticsNode().root as ViewRootForTest
        val insets = WindowInsetsCompat.Builder()
            .setVisible(WindowInsetsCompat.Type.ime(), visible)
            .setInsets(
                WindowInsetsCompat.Type.ime(),
                if (visible) Insets.of(0, 0, 0, 300) else Insets.NONE,
            )
            .build()
        runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(view.view, insets)
        }
        waitForIdle()
    }

    private companion object {
        const val SEARCH_FIELD = "search-field"
        const val SEARCH_RESULTS = "search-results"
    }
}
