package com.crowleysimon.files.testing.robots.storage

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot

/** Destination folder navigation and the real file-operation result screen. */
class DestinationRobot(private val app: FilesActivityRobot) : ScreenRobot<FilesActivityRobot>(app) {
    fun awaitDestination(title: String, listedFolder: String) {
        awaitText(title)
        awaitText(listedFolder)
    }

    fun awaitFolder(name: String) = awaitText(name)

    fun awaitEmptyFolder() = awaitText("No folders here")

    fun awaitChanged(count: Int) = awaitText("Changed $count item" + if (count == 1) "" else "s")

    fun focusDestinations() {
        focusTag(DESTINATION_LIST)
        waitForIdle()
    }

    fun moveDown(times: Int = 1) {
        repeat(times) { press(Key.DirectionDown) }
    }

    fun openFocusedRow() = press(Key.DirectionCenter)

    fun confirmCopyHereWithCall() = press(Key.Call)

    fun goUp() = app.back()

    /** New folder uses Compose keypad input, not native hardware STAR dispatch. */
    fun requestNewFolder() {
        focusDestinations()
        pressKey(Key.Multiply, DESTINATION_LIST)
    }

    fun createNamedFolder(name: String) {
        awaitTag(EDIT_NAME)
        typeText(EDIT_NAME, name)
        pressKey(Key.DirectionCenter, EDIT_NAME)
    }

    fun assertCompletionUnavailable() {
        assertTextAbsent("Copy here")
        assertTagAbsent("hint-Call")
    }

    /** A refused Call must be delivered without manufacturing an operation screen. */
    fun attemptRefusedCall() {
        focusDestinations()
        pressKey(Key.Call, DESTINATION_LIST)
        assertTagAbsent(OPERATION_SCREEN)
    }

    fun assertRefusalDisplayed() = assertTextDisplayed("A folder cannot be copied into itself")

    fun awaitCallHint() = awaitTag("hint-Call")

    fun completeOperation() {
        focusTag(OPERATION_SCREEN)
        waitForIdle()
        pressKey(Key.DirectionCenter, OPERATION_SCREEN)
    }

    private fun press(key: Key) {
        pressKey(key, DESTINATION_LIST)
        waitForIdle()
    }

    private companion object {
        const val DESTINATION_LIST = "destination-list"
        const val EDIT_NAME = "edit-name-field"
        const val OPERATION_SCREEN = "operation-screen"
    }
}
