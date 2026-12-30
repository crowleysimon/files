package com.crowleysimon.files.integration

import android.content.Intent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.crowleysimon.files.data.RecentOpenEntity
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

@HiltAndroidTest
class MainActivityBrowseFlowTest : IntegrationTestBase() {
    @Test
    fun recentsLoadAndTabsSwitchWithArrowKeys() {
        waitForText("one.txt")

        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        composeRule.onNodeWithText("Test storage").assertIsDisplayed()

        pressHome(Key.DirectionLeft)
        waitForText("one.txt")
    }

    @Test
    fun enteringAFolderAndOpeningAFileUsesTheRealProviderAndRoom() {
        registerViewHandler()
        waitForText("one.txt")
        openDocuments()

        composeRule.onNodeWithText("note.md").performClick()
        composeRule.waitUntil(5_000) {
            shadowOf(composeRule.activity).peekNextStartedActivity() != null
        }

        val chooser = nextStartedIntent()
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        val inner = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(inner)
        assertEquals("content", inner!!.data?.scheme)
        assertEquals(
            "${composeRule.activity.packageName}.fileprovider",
            inner.data?.authority,
        )

        composeRule.waitUntil(5_000) {
            runBlocking { recentOpens.all().any { it.path == fixture.note.absolutePath } }
        }
    }

    @Test
    fun openingAFileWithNoHandlerShowsToastInsteadOfChooser() {
        waitForText("one.txt")
        openDocuments()

        composeRule.onNodeWithText("note.md").performClick()
        composeRule.waitUntil(5_000) {
            ShadowToast.getTextOfLatestToast() != null ||
                shadowOf(composeRule.activity).peekNextStartedActivity() != null
        }

        assertNull(nextStartedIntent())
        assertEquals("No app can open this file", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun backWalksFromFolderToRootToRecent() {
        waitForText("one.txt")
        openDocuments()

        back()
        waitForText("archive.zip")
        back()
        waitForText("Documents")
        back()
        waitForText("one.txt")
    }

    @Test
    fun searchFromThePoundKeyOpensAResultThroughTheRealActivityPath() {
        registerViewHandler()
        waitForText("one.txt")
        focusHome()
        dispatchHardware(android.view.KeyEvent.KEYCODE_POUND)
        waitForTag("search-field")

        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        waitForText("note.md")
        composeRule.onNodeWithTag("search-results").requestFocus()
        composeRule.onNodeWithTag("search-results").performKeyInput { pressKey(Key.DirectionCenter) }

        composeRule.waitUntil(5_000) {
            org.robolectric.Shadows.shadowOf(composeRule.activity).peekNextStartedActivity() != null
        }
        assertEquals(Intent.ACTION_CHOOSER, nextStartedIntent()?.action)

        back()
        waitForText("one.txt")
    }

    @Test
    fun callStarAndPoundWhileTheSearchFieldIsFocusedAreConsumedBeforeTheImeAndStayInert() {
        waitForText("one.txt")
        focusHome()
        dispatchHardware(android.view.KeyEvent.KEYCODE_POUND)
        waitForTag("search-field")
        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.waitForIdle()

        listOf(
            android.view.KeyEvent.KEYCODE_CALL,
            android.view.KeyEvent.KEYCODE_STAR,
            android.view.KeyEvent.KEYCODE_POUND,
        ).forEach { keyCode ->
            listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the search field focused must be consumed before the IME",
                    dispatchBeforeIme(keyCode, action),
                )
                composeRule.onNodeWithTag("search-field").assertIsFocused()
                assertEquals("note", editableText("search-field"))
            }
        }
    }

    @Test
    fun starWhileTheRenameFieldIsFocusedIsConsumedBeforeTheImeAndLeavesTheNameAlone() {
        waitForText("one.txt")
        openDocuments()
        focusHome()
        pressHome(Key.DirectionDown)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Three) }
        waitForTag("edit-name-field")
        composeRule.onNodeWithTag("edit-name-field").assertIsFocused()
        assertEquals("note.md", editableText("edit-name-field"))

        listOf(
            android.view.KeyEvent.KEYCODE_CALL,
            android.view.KeyEvent.KEYCODE_STAR,
            android.view.KeyEvent.KEYCODE_POUND,
        ).forEach { keyCode ->
            listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the rename field focused must be consumed before the IME",
                    dispatchBeforeIme(keyCode, action),
                )
                composeRule.onNodeWithTag("edit-name-field").assertIsFocused()
                assertEquals("note.md", editableText("edit-name-field"))
            }
        }
    }

    @Test
    fun keypadDigitsOnSearchAndRenameFieldsAreConsumedBeforeTheImeAndStayDigits() {
        waitForText("one.txt")
        focusHome()
        dispatchHardware(android.view.KeyEvent.KEYCODE_POUND)
        waitForTag("search-field")
        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.waitForIdle()

        listOf(
            android.view.KeyEvent.KEYCODE_8,
            android.view.KeyEvent.KEYCODE_3,
        ).forEach { keyCode ->
            listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the search field focused must be consumed before the IME",
                    dispatchBeforeIme(keyCode, action),
                )
                composeRule.onNodeWithTag("search-field").assertIsFocused()
            }
        }
        assertEquals("note83", editableText("search-field"))

        composeRule.onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        back()
        waitForText("one.txt")

        openDocuments()
        focusHome()
        pressHome(Key.DirectionDown)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Three) }
        waitForTag("edit-name-field")
        composeRule.onNodeWithTag("edit-name-field").assertIsFocused()

        listOf(
            android.view.KeyEvent.KEYCODE_8,
            android.view.KeyEvent.KEYCODE_3,
        ).forEach { keyCode ->
            listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP).forEach { action ->
                assertTrue(
                    "$keyCode action $action with the rename field focused must be consumed before the IME",
                    dispatchBeforeIme(keyCode, action),
                )
                composeRule.onNodeWithTag("edit-name-field").assertIsFocused()
            }
        }
        assertEquals("83", editableText("edit-name-field"))
    }

    @Test
    fun searchQueryIsDiscardedAfterLeavingTheScreen() {
        waitForText("one.txt")
        focusHome()
        composeRule.onNodeWithTag("hint-#").performClick()
        waitForTag("search-field")

        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        waitForText("note.md")
        back()
        waitForText("one.txt")

        composeRule.onNodeWithTag("hint-#").performClick()
        waitForTag("search-field")
        val text = composeRule.onNodeWithTag("search-field")
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text
        assertEquals("", text)
    }

    @Test
    fun starOpensActionsAndTheNumberedDetailsRoute() {
        waitForText("one.txt")
        focusHome()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")

        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Eight) }
        waitForText("Details")
        composeRule.onNodeWithText("one.txt").assertIsDisplayed()

        back()
        waitForText("Actions")
        back()
        waitForText("one.txt")
    }

    @Test
    fun newFolderAndRenameWriteRealFiles() {
        waitForText("one.txt")
        openDocuments()

        focusHome()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Seven) }
        waitForText("New folder")
        composeRule.onNodeWithTag("edit-name-field").performTextInput("Archive")
        composeRule.onNodeWithTag("edit-name-field").performKeyInput { pressKey(Key.DirectionCenter) }
        waitForText("note.md")
        assertTrue(fixture.file("Documents/sub/Archive").isDirectory)

        focusHome()
        pressHome(Key.DirectionDown)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Three) }
        waitForTag("edit-name-field")
        composeRule.onNodeWithTag("edit-name-field").performTextReplacement("renamed.md")
        composeRule.onNodeWithTag("edit-name-field").performKeyInput { pressKey(Key.DirectionCenter) }
        waitForText("renamed.md")
        assertFalse(fixture.note.exists())
        assertTrue(fixture.file("Documents/renamed.md").isFile)
    }

    @Test
    fun deleteCancelKeepsAndConfirmDeletesTheFileAndItsOpenHistory() {
        waitForText("one.txt")
        openDocuments()
        runBlocking { recentOpens.upsert(RecentOpenEntity(fixture.note.absolutePath, 123L)) }

        focusHome()
        pressHome(Key.DirectionDown)
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Seven) }
        waitForText("Delete")

        back()
        waitForText("Actions")
        assertTrue(fixture.note.isFile)

        back()
        waitForText("note.md")
        focusHome()
        composeRule.onNodeWithText("note.md").assertIsSelected()
        dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        waitForText("Actions")
        composeRule.onNodeWithTag("actions-list").requestFocus()
        composeRule.onNodeWithTag("actions-list").performKeyInput { pressKey(Key.Seven) }
        waitForText("Delete")
        composeRule.onNodeWithTag("confirm-action").performClick()

        waitForText("Changed 1 item")
        composeRule.onNodeWithTag("hint-OK").performClick()
        waitForText("report.txt")
        assertFalse(fixture.note.exists())
        composeRule.waitUntil(5_000) {
            runBlocking { recentOpens.all().none { it.path == fixture.note.absolutePath } }
        }
    }

    private fun openDocuments() {
        focusHome()
        pressHome(Key.DirectionRight)
        waitForText("Documents")
        pressHome(Key.Two)
        pressHome(Key.DirectionCenter)
        waitForText("note.md")
    }
}
