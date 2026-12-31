package com.crowleysimon.files.testing.robots

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.data.RecentOpenDao
import java.io.File
import kotlinx.coroutines.runBlocking

/** Layer-4 robot for the Files home grid (Recent & Files tabs, selection, and hints). */
class FilesHomeRobot internal constructor(private val app: FilesActivityRobot) {
    fun awaitEntry(name: String) = app.awaitText(name)

    fun awaitEntryGone(name: String) = app.awaitTextGone(name)

    fun assertEntryDisplayed(name: String) = app.assertTextDisplayed(name)

    fun assertEntryAbsent(name: String) = app.assertTextAbsent(name)

    fun assertEntrySelected(name: String) = app.assertTextSelected(name)

    fun focus() {
        app.focusTag(HOME_LIST)
        app.waitForIdle()
    }

    fun selectAt(position: Int, expectedName: String) {
        repeat(position - 1) { app.pressKey(Key.DirectionDown, HOME_LIST) }
        assertEntrySelected(expectedName)
    }

    fun focusAt(position: Int, expectedName: String) {
        focus()
        selectAt(position, expectedName)
    }

    fun switchToFilesTab() {
        focus()
        app.pressKey(Key.DirectionRight, HOME_LIST)
    }

    fun switchToRecentTab() {
        app.pressKey(Key.DirectionLeft, HOME_LIST)
    }

    fun openFolderAt(position: Int, expectedEntry: String) {
        focus()
        app.pressKey(app.numberKey(position), HOME_LIST)
        app.pressKey(Key.DirectionCenter, HOME_LIST)
        awaitEntry(expectedEntry)
    }

    fun openFolderFromRecent(
        folderEntry: String,
        position: Int,
        expectedEntry: String,
    ) {
        switchToFilesTab()
        awaitEntry(folderEntry)
        openFolderAt(position, expectedEntry)
    }

    fun clickEntry(name: String) = app.clickText(name)

    fun openFolderByClick(folderName: String, expectedEntry: String) {
        clickEntry(folderName)
        awaitEntry(expectedEntry)
    }

    fun moveFocusDown() = app.pressKey(Key.DirectionDown, HOME_LIST)

    fun toggleFocusedSelection() = app.pressKey(Key.DirectionCenter, HOME_LIST)

    fun clickCallHint() = app.clickTag("hint-Call")

    fun clickOkHint() = app.clickTag("hint-OK")

    fun awaitSelectionCount(count: Int) = app.awaitTextContaining("$count selected")

    fun awaitSelectionCountGone(count: Int) = app.awaitTextContainingGone("$count selected")

    fun entryTop(name: String): Float = app.textTop(name)

    fun awaitDiskExists(file: File) = app.waitUntil(5_000) { file.exists() }

    fun awaitDiskDeleted(file: File) = app.waitUntil(5_000) { !file.exists() }

    fun awaitDirectoryCreated(root: File, name: String) {
        app.waitUntil(5_000) { root.walk().any { it.name == name && it.isDirectory } }
    }

    fun awaitRecentOpen(recentOpens: RecentOpenDao, path: String) {
        app.waitUntil(5_000) { runBlocking { recentOpens.all().any { it.path == path } } }
    }

    fun awaitRecentOpenRemoved(recentOpens: RecentOpenDao, path: String) {
        app.waitUntil(5_000) { runBlocking { recentOpens.all().none { it.path == path } } }
    }

    private companion object {
        const val HOME_LIST = "home-list"
    }
}
