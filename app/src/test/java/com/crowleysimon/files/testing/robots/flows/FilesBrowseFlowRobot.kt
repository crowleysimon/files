package com.crowleysimon.files.testing.robots.flows

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.data.RecentOpenDao
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.testing.robots.integration.FilesHomeRobot
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

/** Keyboard navigation through the real recent and storage file lists. */
class FilesBrowseFlowRobot(
    app: FilesActivityRobot,
    private val home: FilesHomeRobot,
) : ScreenRobot<FilesActivityRobot>(app) {
    fun openDocuments() {
        home.focusFiles()
        home.pressGridKey(Key.DirectionRight)
        home.awaitFile("Documents")
        home.pressGridKey(Key.Two)
        home.pressGridKey(Key.DirectionCenter)
        home.awaitFile("note.md")
    }

    fun selectNoteForAction() {
        home.focusFiles()
        home.pressGridKey(Key.Two)
        home.assertFileSelected("note.md")
    }

    fun openNote() = home.clickFile("note.md")

    fun awaitActivityStarted() {
        waitUntil(5_000) {
            shadowOf(driver.activity).peekNextStartedActivity() != null
        }
    }

    fun awaitFileOpenResult() {
        waitUntil(5_000) {
            ShadowToast.getTextOfLatestToast() != null ||
                shadowOf(driver.activity).peekNextStartedActivity() != null
        }
    }

    fun awaitRecentOpen(recentOpens: RecentOpenDao, path: String) {
        waitUntil(5_000) {
            runBlocking { recentOpens.all().any { it.path == path } }
        }
    }

    fun awaitRecentOpenRemoved(recentOpens: RecentOpenDao, path: String) {
        waitUntil(5_000) {
            runBlocking { recentOpens.all().none { it.path == path } }
        }
    }
}
