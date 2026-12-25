package com.crowleysimon.files.testing.robots.storage

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot

/** Settings keypad navigation and its real Storage destination. */
class SettingsRobot(
    app: FilesActivityRobot,
    private val files: FilesStorageRobot,
) : ScreenRobot<FilesActivityRobot>(app) {
    fun openFromFilesRoot() {
        files.focusFiles()
        files.openActionsWithStar()
        files.chooseActionsItem(5)
        awaitText("Settings")
        awaitRow("Sort: Name")
    }

    fun focusSettings() {
        focusTag(SETTINGS_LIST)
        waitForIdle()
    }

    fun showHiddenFiles() {
        focusSettings()
        moveToHiddenFiles()
        press(Key.DirectionRight)
        awaitRow("Hidden files: Shown")
    }

    fun hideHiddenFiles() {
        focusSettings()
        moveToHiddenFiles()
        press(Key.DirectionLeft)
        awaitRow("Hidden files: Hidden")
    }

    fun useDescendingOrder() {
        focusSettings()
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        awaitRow("Order: Descending")
    }

    fun cycleHintBarForward() {
        focusSettings()
        repeat(3) { press(Key.DirectionDown) }
        press(Key.DirectionRight)
    }

    fun awaitHintBarCompact() = awaitRow("Hint bar: Compact")

    fun turnHintBarOff() {
        press(Key.DirectionRight)
        awaitRow("Hint bar: Off")
    }

    fun awaitHintBarFull() = awaitRow("Hint bar: Full")

    fun assertHintBarAbsent() = assertTagAbsent(HINT_BAR)

    fun awaitHintBar() = awaitTag(HINT_BAR)

    fun openStorageInfo() {
        focusSettings()
        repeat(5) { press(Key.DirectionDown) }
        press(Key.DirectionCenter)
    }

    fun awaitStorageInfo() {
        awaitText("Storage")
        awaitText("Test storage")
        awaitText("Internal")
    }

    fun awaitSettings() = awaitText("Settings")

    private fun moveToHiddenFiles() {
        repeat(2) { press(Key.DirectionDown) }
    }

    private fun awaitRow(text: String) = files.awaitTextContaining(text)

    private fun press(key: Key) {
        pressKey(key, SETTINGS_LIST)
        waitForIdle()
    }

    private companion object {
        const val SETTINGS_LIST = "settings-list"
        const val HINT_BAR = "hint-bar"
    }
}
