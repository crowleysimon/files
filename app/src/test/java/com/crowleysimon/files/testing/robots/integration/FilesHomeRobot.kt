package com.crowleysimon.files.testing.robots.integration

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot

/** The real Files home grid exposed to activity flows without Compose mechanics. */
class FilesHomeRobot(private val app: FilesActivityRobot) : ScreenRobot<FilesActivityRobot>(app) {
    fun awaitFile(name: String) = awaitText(name)

    fun focusFiles() {
        focusTag(GRID)
        waitForIdle()
    }

    fun pressGridKey(key: Key) = pressKey(key, GRID)

    fun selectFileWithKeyboard(name: String, key: Key) {
        awaitFile(name)
        focusFiles()
        pressGridKey(key)
        assertFileSelected(name)
    }

    fun assertFileSelected(name: String) = assertTextSelected(name)

    fun assertFileDisplayed(name: String) = assertTextDisplayed(name)


    fun clickFile(name: String) = clickText(name)

    fun clickHint(hint: String) = clickTag("hint-$hint")

    fun assertHintDisplayed(hint: String) = assertTagDisplayed("hint-$hint")

    fun assertHintAbsent(hint: String) = assertTagAbsent("hint-$hint")

    fun openActionsWithStar() {
        app.dispatchHardware(android.view.KeyEvent.KEYCODE_STAR)
        awaitTag("actions-list")
    }

    private companion object { const val GRID = "home-list" }
}
