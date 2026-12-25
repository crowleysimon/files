package com.crowleysimon.files.testing.robots.storage

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.testing.robots.integration.FilesHomeRobot
import java.io.File

/** Real Files activity navigation, Actions, selection, and edit-name flows. */
class FilesStorageRobot(private val app: FilesActivityRobot) : ScreenRobot<FilesActivityRobot>(app) {
    private val home = FilesHomeRobot(app)

    fun awaitFile(name: String) = awaitText(name)

    fun awaitFileGone(name: String) = awaitTextGone(name)

    fun awaitLabel(text: String) = awaitText(text)

    fun awaitActions() = awaitTag(ACTIONS_LIST)

    fun assertFileExists(name: String) = assertTextExists(name)

    fun assertFileAbsent(name: String) = assertTextAbsent(name)

    fun assertFileDisplayed(name: String) = assertTextDisplayed(name)

    fun assertFileSelected(name: String) = assertTextSelected(name)

    fun assertLabelExists(text: String) = assertTextExists(text)

    fun assertLabelAbsent(text: String) = assertTextAbsent(text)

    fun assertLabelDisplayed(text: String) = assertTextDisplayed(text)

    fun focusFiles() = home.focusFiles()

    fun focusFile(position: Int, name: String) {
        focusFiles()
        selectFileAt(position, name)
    }

    fun selectFileAt(position: Int, name: String) {
        home.pressGridKey(numberKey(position))
        assertFileSelected(name)
    }

    fun openDocumentsFromRecent() {
        showFilesTab()
        enterDocumentsFromFilesRoot()
    }

    fun showFilesTab() {
        focusFiles()
        home.pressGridKey(Key.DirectionRight)
        awaitFile("Documents")
    }

    fun showRecentTab() {
        home.pressGridKey(Key.DirectionLeft)
        awaitFile("one.txt")
    }

    fun enterDocumentsFromFilesRoot() {
        focusFiles()
        home.pressGridKey(Key.Two)
        home.pressGridKey(Key.DirectionCenter)
        awaitFile("note.md")
    }

    fun openDocumentsByClick() {
        clickText("Documents")
        awaitFile("note.md")
    }

    /** Preserve routes that intentionally return before waiting for the folder listing. */
    fun clickDocumentsShortcut() = clickText("Documents")

    fun moveHomeFocusDown() = home.pressGridKey(Key.DirectionDown)

    fun toggleFocusedSelection() = home.pressGridKey(Key.DirectionCenter)

    fun openActionsWithStar() = home.openActionsWithStar()

    fun openActionsWithStarTitle() {
        app.dispatchHardware(KeyEvent.KEYCODE_STAR)
        awaitText("Actions")
    }

    fun chooseActionsItem(position: Int) {
        focusTag(ACTIONS_LIST)
        waitForIdle()
        pressKey(numberKey(position), ACTIONS_LIST)
    }

    fun openSelectionActionsWithCall() {
        app.dispatchHardware(KeyEvent.KEYCODE_CALL)
        awaitActions()
    }

    fun openDetailsFromActions() = clickText("Details", substring = true)

    fun openRenameFromActions() = clickText("Rename", substring = true)

    fun openDeleteFromActions() = clickText("Delete", substring = true)

    fun openNewFolderFromActions() = clickText("New folder", substring = true)

    fun openSettingsFromActions() = clickText("Settings", substring = true)

    fun replaceNameAndSubmit(name: String) {
        awaitTag(EDIT_NAME)
        replaceText(EDIT_NAME, name)
        submitText(EDIT_NAME)
    }

    fun confirmDialog(label: String) = clickText(label)

    fun confirmBatchAction() = clickTag("confirm-action")

    fun awaitSelectionCount(count: Int) = awaitTextContaining("$count selected")

    fun awaitSelectionCountGone(count: Int) = awaitTextContainingGone("$count selected")

    fun awaitBatchDeleteConfirmation(count: Int) = awaitTextContaining("Delete $count items?")

    /** Same single-match semantics as waitUntilExactlyOneExists(hasText(substring = true)). */
    fun awaitTextContaining(text: String) {
        waitUntil(5_000) {
            runCatching { assertTextExists(text, substring = true) }.isSuccess
        }
    }

    /** Same absence semantics as waitUntilDoesNotExist(hasText(substring = true)). */
    fun awaitTextContainingGone(text: String) {
        waitUntil(5_000) {
            runCatching { assertTextAbsent(text, substring = true) }.isSuccess
        }
    }

    fun awaitExists(file: File) = waitUntil(5_000) { file.exists() }

    fun awaitDeleted(file: File) = waitUntil(5_000) { !file.exists() }

    fun awaitDirectory(root: File, name: String) {
        waitUntil(5_000) { root.walk().any { it.name == name && it.isDirectory } }
    }

    fun fileTop(name: String): Float = boundsInRootOfText(name).top

    fun recreateActivity() {
        app.recreateActivity()
        app.waitForIdle()
    }

    fun goBack() = app.back()

    private fun numberKey(position: Int): Key = when (position) {
        1 -> Key.One
        2 -> Key.Two
        3 -> Key.Three
        4 -> Key.Four
        5 -> Key.Five
        6 -> Key.Six
        7 -> Key.Seven
        8 -> Key.Eight
        9 -> Key.Nine
        else -> error("Unsupported keypad position $position")
    }

    private companion object {
        const val ACTIONS_LIST = "actions-list"
        const val EDIT_NAME = "edit-name-field"
    }
}
