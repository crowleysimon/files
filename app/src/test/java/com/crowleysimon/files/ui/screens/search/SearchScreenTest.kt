package com.crowleysimon.files.ui.screens.search

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.ui.theme.FilesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    // Robolectric cannot exercise the IME, so drive the same WindowInsets state Compose reads.
    private fun setImeVisible(visible: Boolean) {
        val view = composeRule.onRoot().fetchSemanticsNode().root as ViewRootForTest
        val insets = WindowInsetsCompat.Builder()
            .setVisible(WindowInsetsCompat.Type.ime(), visible)
            .setInsets(
                WindowInsetsCompat.Type.ime(),
                if (visible) Insets.of(0, 0, 0, 300) else Insets.NONE,
            )
            .build()
        composeRule.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(view.view, insets)
        }
        composeRule.waitForIdle()
    }

    private val result = FileEntry(
        path = "/storage/note.txt",
        name = "note.txt",
        isDirectory = false,
        size = 12,
        modifiedAt = 0,
        addedAt = 0,
        mimeType = "text/plain",
        isHidden = false,
    )

    @Test
    fun hardwareDigitsAreLiteralCharactersInTheQuery() {
        var query by mutableStateOf("podnews")
        composeRule.setContent {
            FilesTheme {
                SearchScreen(
                    query = query,
                    results = emptyList(),
                    searching = false,
                    scopePath = null,
                    onQueryChange = { query = it },
                    onSubmit = {},
                    onOpenResult = {},
                    onActions = {},
                )
            }
        }

        composeRule.onNodeWithTag("search-field").performKeyInput { pressKey(Key.Two) }
        composeRule.runOnIdle { assertEquals("podnews2", query) }
    }

    @Test
    fun downSubmitsAndHandsFocusToResultsWhileUpReturnsToTheField() {
        var submitted = 0
        composeRule.setContent {
            FilesTheme {
                SearchScreen(
                    query = "note",
                    results = listOf(result),
                    searching = false,
                    scopePath = null,
                    onQueryChange = {},
                    onSubmit = { submitted++ },
                    onOpenResult = {},
                    onActions = {},
                )
            }
        }

        composeRule.onNodeWithTag("search-field").requestFocus()
        composeRule.onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.runOnIdle { assertEquals(1, submitted) }
        composeRule.onNodeWithTag("search-results").assertIsFocused()

        composeRule.onNodeWithTag("search-results").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithTag("search-field").assertIsFocused()
    }

    @Test
    fun fieldHintsNameBackEraseWhileTextRemainsAndEraseOnTap() {
        var query by mutableStateOf("note")
        var backed = 0
        composeRule.setContent {
            FilesTheme {
                SearchScreen(
                    query = query,
                    results = emptyList(),
                    searching = false,
                    scopePath = null,
                    onQueryChange = { query = it },
                    onSubmit = {},
                    onOpenResult = {},
                    onActions = {},
                    onBack = { backed++ },
                )
            }
        }

        composeRule.onNodeWithText("Erase").assertExists()
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.runOnIdle { assertEquals("not", query) }

        composeRule.runOnUiThread { query = "" }
        composeRule.onNodeWithText("Close").assertExists()
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.runOnIdle { assertEquals(1, backed) }
    }

    @Test
    fun resultsHintSubmitsAndMovesFocusToTheResults() {
        var submitted = 0
        composeRule.setContent {
            FilesTheme {
                SearchScreen(
                    query = "note",
                    results = listOf(result),
                    searching = false,
                    scopePath = null,
                    onQueryChange = {},
                    onSubmit = { submitted++ },
                    onOpenResult = {},
                    onActions = {},
                )
            }
        }

        composeRule.onNodeWithTag("hint-▼").performClick()
        composeRule.runOnIdle { assertEquals(1, submitted) }
        composeRule.onNodeWithTag("search-results").assertIsFocused()
        composeRule.onNodeWithTag("hint-✱").assertExists()
        composeRule.onNodeWithTag("hint-▲").assertExists()
        composeRule.onNodeWithTag("hint-OK").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Back").assertDoesNotExist()
    }

    @Test
    fun hardwareBackErasesQueryWhileTextRemainsThenCloses() {
        var query by mutableStateOf("note")
        var backed = 0
        composeRule.setContent {
            FilesTheme {
                SearchScreen(
                    query = query,
                    results = emptyList(),
                    searching = false,
                    scopePath = null,
                    onQueryChange = { query = it },
                    onSubmit = {},
                    onOpenResult = {},
                    onActions = {},
                    onBack = { backed++ },
                )
            }
        }

        composeRule.onNodeWithTag("search-field").assertIsFocused()
        setImeVisible(false)
        composeRule.onNodeWithText("Erase").assertExists()

        pressBack()
        composeRule.runOnIdle { assertEquals("not", query) }
        pressBack()
        composeRule.runOnIdle { assertEquals("no", query) }
        pressBack()
        composeRule.runOnIdle { assertEquals("n", query) }
        pressBack()
        composeRule.runOnIdle { assertEquals("", query) }

        composeRule.onNodeWithText("Close").assertExists()
        pressBack()
        composeRule.runOnIdle { assertEquals(1, backed) }
    }

    @Test
    fun backHintNamesEraseWhileTextRemainsEvenWithTheImeUp() {
        var query by mutableStateOf("note")
        var backed = 0
        composeRule.setContent {
            FilesTheme {
                SearchScreen(
                    query = query,
                    results = emptyList(),
                    searching = false,
                    scopePath = null,
                    onQueryChange = { query = it },
                    onSubmit = {},
                    onOpenResult = {},
                    onActions = {},
                    onBack = { backed++ },
                )
            }
        }

        // TT9 on the F25 maps Back to its backspace key, so hardware Back
        // erases while text remains instead of hiding the IME. The hint must
        // name that, and tapping it is the fallback for the swallowed press.
        setImeVisible(true)
        composeRule.onNodeWithText("Erase").assertExists()
        composeRule.onNodeWithText("Close").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.runOnIdle { assertEquals("not", query) }

        composeRule.runOnUiThread { query = "" }
        composeRule.onNodeWithText("Close").assertExists()
        composeRule.onNodeWithText("Erase").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.runOnIdle { assertEquals(1, backed) }
    }

    @Test
    fun failureAndTruncationAreNotDisplayedAsAnEmptyResultSet() {
        composeRule.setContent {
            FilesTheme {
                SearchScreen(
                    query = "file", results = emptyList(), searching = false,
                    scopePath = null, onQueryChange = {}, onSubmit = {}, onOpenResult = {}, onActions = {},
                    error = ListingError.Unavailable, truncated = true,
                )
            }
        }

        composeRule.onNodeWithText("Storage or MediaStore is unavailable").assertExists()
        composeRule.onNodeWithText("Not all files were searched; the result limit or folder depth was reached.").assertExists()
        composeRule.onNodeWithText("No files match").assertDoesNotExist()
    }
}
