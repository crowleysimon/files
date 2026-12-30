package com.crowleysimon.files.testing.robots

import androidx.compose.ui.input.key.Key

/** Layer-4 robot for the copy/move Destination picker and Operation result screen. */
class DestinationRobot internal constructor(private val app: FilesActivityRobot) {
    fun awaitDestination(title: String, listedFolder: String) {
        app.awaitText(title)
        app.awaitText(listedFolder)
    }

    fun awaitFolder(name: String) = app.awaitText(name)

    fun awaitEmptyFolder() = app.awaitText("No folders here")

    fun awaitChanged(count: Int) = app.awaitText("Changed $count item" + if (count == 1) "" else "s")

    fun focus() {
        app.focusTag(DESTINATION_LIST)
        app.waitForIdle()
    }

    fun moveDown(times: Int = 1) {
        repeat(times) { press(Key.DirectionDown) }
    }

    fun openFocusedRow() = press(Key.DirectionCenter)

    fun confirmCopyHereWithCall() = press(Key.Call)

    fun goUp() = app.back()

    /** New folder uses Compose keypad input, not native hardware STAR dispatch. */
    fun requestNewFolder() {
        focus()
        app.pressKey(Key.Multiply, DESTINATION_LIST)
    }

    fun createNamedFolder(name: String) {
        app.editName.awaitField()
        app.editName.typeName(name)
        app.editName.submit()
    }

    fun awaitRefusal() = app.awaitText(SELF_COPY_REFUSAL)

    fun assertCompletionUnavailable() {
        app.assertTextAbsent("Copy here")
        app.assertTagAbsent("hint-Call")
    }

    /** A refused Call must be delivered without manufacturing an operation screen. */
    fun attemptRefusedCall() {
        focus()
        app.pressKey(Key.Call, DESTINATION_LIST)
        app.assertTagAbsent(OPERATION_SCREEN)
    }

    fun assertRefusalDisplayed() = app.assertTextDisplayed(SELF_COPY_REFUSAL)

    fun awaitCallHint() = app.awaitTag("hint-Call")

    fun completeOperation() {
        app.focusTag(OPERATION_SCREEN)
        app.waitForIdle()
        app.pressKey(Key.DirectionCenter, OPERATION_SCREEN)
    }

    private fun press(key: Key) {
        app.pressKey(key, DESTINATION_LIST)
        app.waitForIdle()
    }

    private companion object {
        const val DESTINATION_LIST = "destination-list"
        const val OPERATION_SCREEN = "operation-screen"
        const val SELF_COPY_REFUSAL = "A folder cannot be copied into itself"
    }
}
