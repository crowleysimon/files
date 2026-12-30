package com.crowleysimon.files.integration

import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Test

@HiltAndroidTest
class MainActivityStateFlowTest : IntegrationTestBase() {
    @Test
    fun focusedRecentRowSurvivesATabRoundTrip() {
        home.awaitEntry("one.txt")
        home.assertEntrySelected("one.txt")

        home.switchToFilesTab()
        home.awaitEntry("Documents")
        home.switchToRecentTab()
        home.awaitEntry("one.txt")

        home.assertEntrySelected("one.txt")
    }

    @Test
    fun focusedRecentRowSurvivesAPushedScreen() {
        home.awaitEntry("one.txt")
        home.assertEntrySelected("one.txt")
        home.focus()
        app.actions.openWithStarAwaitingTitle()

        app.back()
        home.awaitEntry("one.txt")
        home.assertEntrySelected("one.txt")
    }

    @Test
    fun activityRecreationKeepsTheFolderAndItsFocus() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")
        home.selectAt(2, "note.md")

        app.recreateActivity()

        home.awaitEntry("note.md")
        home.assertEntrySelected("note.md")
    }
}
