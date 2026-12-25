package com.crowleysimon.files.integration

import com.crowleysimon.files.testing.robots.storage.FilesStorageRobot
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Test

@HiltAndroidTest
class MainActivityStateFlowTest : IntegrationTestBase() {
    private val files = FilesStorageRobot(app)

    @Test
    fun focusedRecentRowSurvivesATabRoundTrip() {
        files.awaitFile("one.txt")
        files.assertFileSelected("one.txt")

        files.showFilesTab()
        files.showRecentTab()

        files.assertFileSelected("one.txt")
    }

    @Test
    fun focusedRecentRowSurvivesAPushedScreen() {
        files.awaitFile("one.txt")
        files.assertFileSelected("one.txt")
        files.focusFiles()
        files.openActionsWithStarTitle()

        files.goBack()
        files.awaitFile("one.txt")
        files.assertFileSelected("one.txt")
    }

    @Test
    fun activityRecreationKeepsTheFolderAndItsFocus() {
        files.awaitFile("one.txt")
        files.openDocumentsFromRecent()
        files.selectFileAt(2, "note.md")

        files.recreateActivity()

        files.awaitFile("note.md")
        files.assertFileSelected("note.md")
    }
}
