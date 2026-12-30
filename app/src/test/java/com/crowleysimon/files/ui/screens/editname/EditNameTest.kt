package com.crowleysimon.files.ui.screens.editname

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performTextReplacement
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.crowleysimon.files.ui.theme.FilesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EditNameTest {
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

    @Test
    fun hardwareDigitsAreLiteralCharacters() {
        composeRule.setContent {
            FilesTheme {
                EditNameScreen(
                    initialName = "note",
                    isDirectory = false,
                    saving = false,
                    nameError = null,
                    failure = null,
                    onSave = {},
                )
            }
        }

        composeRule.onNodeWithTag("edit-name-field").performKeyInput { pressKey(Key.Two) }
        composeRule.onNodeWithTag("edit-name-field").assertTextContains("2")
    }

    @Test
    fun prefilledNameSavesExplicitlyAndInvalidNamesDoNot() {
        var saved: String? = null
        composeRule.setContent {
            FilesTheme {
                EditNameScreen(
                    initialName = "old.txt",
                    isDirectory = false,
                    saving = false,
                    nameError = null,
                    failure = null,
                    onSave = { saved = it },
                )
            }
        }

        composeRule.onNodeWithTag("edit-name-field").assertTextContains("old.txt")
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("/")
        composeRule.onNodeWithTag("edit-name-field").performImeAction()
        composeRule.runOnIdle { assertNull(saved) }
        composeRule.onNodeWithText("A name cannot contain / or \\").assertIsDisplayed()

        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("new.txt")
        composeRule.onNodeWithTag("edit-name-field").performImeAction()
        composeRule.runOnIdle { assertEquals("new.txt", saved) }
    }

    @Test
    fun fieldHintsEraseTextMoveFocusToSaveAndOkSaves() {
        var saved: String? = null
        composeRule.setContent {
            FilesTheme {
                EditNameScreen(
                    initialName = "note",
                    isDirectory = false,
                    saving = false,
                    nameError = null,
                    failure = null,
                    onSave = { saved = it },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Erase").assertIsDisplayed()
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("note")
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.onNodeWithTag("edit-name-field").assertTextContains("not")

        composeRule.onNodeWithTag("hint-▼").performClick()
        composeRule.onNodeWithTag("edit-name-save").assertIsFocused()
        composeRule.onNodeWithTag("hint-Back").assertDoesNotExist()

        composeRule.onNodeWithTag("hint-OK").performClick()
        composeRule.runOnIdle { assertEquals("not", saved) }
    }

    @Test
    fun hardwareBackErasesWhileTextRemainsThenCloses() {
        var backed = 0
        composeRule.setContent {
            FilesTheme {
                EditNameScreen(
                    initialName = "note",
                    isDirectory = false,
                    saving = false,
                    nameError = null,
                    failure = null,
                    onSave = {},
                    onBack = { backed++ },
                )
            }
        }

        composeRule.onNodeWithTag("edit-name-field").assertIsFocused()
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("note")
        setImeVisible(false)
        composeRule.onNodeWithText("Erase").assertIsDisplayed()

        pressBack()
        composeRule.onNodeWithTag("edit-name-field").assertTextContains("not")
        pressBack()
        composeRule.onNodeWithTag("edit-name-field").assertTextContains("no")
        pressBack()
        composeRule.onNodeWithTag("edit-name-field").assertTextContains("n")
        pressBack()

        composeRule.onNodeWithText("Close").assertIsDisplayed()
        pressBack()
        composeRule.runOnIdle { assertEquals(1, backed) }
    }

    @Test
    fun backHintNamesEraseWhileTextRemainsEvenWithTheImeUp() {
        var backed = 0
        composeRule.setContent {
            FilesTheme {
                EditNameScreen(
                    initialName = "note",
                    isDirectory = false,
                    saving = false,
                    nameError = null,
                    failure = null,
                    onSave = {},
                    onBack = { backed++ },
                )
            }
        }

        // TT9 on the F25 maps Back to its backspace key, so hardware Back
        // erases while text remains instead of hiding the IME. The hint must
        // name that, and tapping it is the fallback for the swallowed press.
        setImeVisible(true)
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("note")
        composeRule.onNodeWithText("Erase").assertIsDisplayed()
        composeRule.onNodeWithText("Close").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.onNodeWithTag("edit-name-field").assertTextContains("not")

        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("")
        composeRule.onNodeWithText("Close").assertIsDisplayed()
        composeRule.onNodeWithText("Erase").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Back").performClick()
        composeRule.runOnIdle { assertEquals(1, backed) }
    }
}
