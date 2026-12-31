package com.crowleysimon.files.testing.robots

import androidx.compose.ui.input.key.Key

/** Layer-4 robot for Settings keypad navigation and its Storage info screen. */
class SettingsRobot internal constructor(private val app: FilesActivityRobot) {
    fun openFromFilesRoot() {
        app.home.focus()
        app.actions.openWithStar()
        app.actions.choose(5)
        app.awaitText("Settings")
        app.awaitTextContaining("Sort: Name")
    }

    fun awaitOpen() = app.awaitText("Settings")

    fun focus() {
        app.focusTag(SETTINGS_LIST)
        app.waitForIdle()
    }

    fun showHiddenFiles() {
        focus()
        moveToHiddenFiles()
        press(Key.DirectionRight)
        app.awaitTextContaining("Hidden files: Shown")
    }

    fun hideHiddenFiles() {
        focus()
        moveToHiddenFiles()
        press(Key.DirectionLeft)
        app.awaitTextContaining("Hidden files: Hidden")
    }

    fun useDescendingOrder() {
        focus()
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        app.awaitTextContaining("Order: Descending")
    }

    fun cycleHintBarForward() {
        focus()
        repeat(3) { press(Key.DirectionDown) }
        press(Key.DirectionRight)
    }

    fun awaitHintBarCompact() = app.awaitTextContaining("Hint bar: Compact")

    fun turnHintBarOff() {
        press(Key.DirectionRight)
        app.awaitTextContaining("Hint bar: Off")
    }

    fun awaitHintBarFull() = app.awaitTextContaining("Hint bar: Full")

    fun openStorageInfo() {
        focus()
        repeat(5) { press(Key.DirectionDown) }
        press(Key.DirectionCenter)
    }

    fun awaitStorageInfo(storageLabel: String) {
        app.awaitText("Storage")
        app.awaitText(storageLabel)
        app.awaitText("Internal")
    }

    private fun moveToHiddenFiles() {
        repeat(2) { press(Key.DirectionDown) }
    }

    private fun press(key: Key) {
        app.pressKey(key, SETTINGS_LIST)
        app.waitForIdle()
    }

    private companion object {
        const val SETTINGS_LIST = "settings-list"
    }
}
