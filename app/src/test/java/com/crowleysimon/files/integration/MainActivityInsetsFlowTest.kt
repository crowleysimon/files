package com.crowleysimon.files.integration

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.flows.FilesActionsFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesHintBarFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesSearchFlowRobot
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Test

@HiltAndroidTest
class MainActivityInsetsFlowTest : IntegrationTestBase() {
    private val search = FilesSearchFlowRobot(app, home)
    private val actions = FilesActionsFlowRobot(app)
    private val hintBar = FilesHintBarFlowRobot(app)

    @Test
    fun hintBarStaysPinnedAcrossHomeActionsDetailsSearchStorageAndSettings() {
        home.awaitFile("one.txt")
        hintBar.assertPinnedToBottom()

        home.focusFiles()
        actions.openWithStar()
        hintBar.assertHidden()
        actions.focusList()
        actions.chooseDetails()
        waitForText("Details")
        hintBar.assertHidden()
        back()
        waitForText("Actions")
        back()
        home.awaitFile("one.txt")

        search.openFromHint()
        hintBar.assertPinnedToBottom()
        back()
        home.awaitFile("one.txt")

        home.focusFiles()
        home.pressGridKey(Key.DirectionRight)
        home.awaitFile("Documents")
        home.pressGridKey(Key.DirectionDown)
        home.pressGridKey(Key.DirectionDown)
        actions.openWithStar()
        actions.focusList()
        actions.chooseStorage()
        waitForText("Storage")
        hintBar.assertHidden()
        back()
        waitForText("Actions")
        actions.focusList()
        actions.chooseSettings()
        waitForText("Settings")
        hintBar.assertPinnedToBottom()
    }
}
