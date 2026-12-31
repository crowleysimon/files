package com.crowleysimon.files.testing.robots

import android.view.KeyEvent

/** Layer-4 robot for the numbered Actions menu and its confirmation dialogs. */
class ActionsRobot internal constructor(private val app: FilesActivityRobot) {
    fun awaitOpen() = app.awaitTag(ACTIONS_LIST)

    fun awaitTitle() = app.awaitText("Actions")

    fun assertClosed() = app.assertTagAbsent(ACTIONS_LIST)

    fun openWithStar() {
        app.dispatchHardware(KeyEvent.KEYCODE_STAR)
        awaitOpen()
    }

    fun openWithStarAwaitingTitle() {
        app.dispatchHardware(KeyEvent.KEYCODE_STAR)
        awaitTitle()
    }

    fun openForSelectionWithCall() {
        app.dispatchHardware(KeyEvent.KEYCODE_CALL)
        awaitOpen()
    }

    fun choose(position: Int) {
        app.focusTag(ACTIONS_LIST)
        app.waitForIdle()
        app.pressKey(app.numberKey(position), ACTIONS_LIST)
    }

    fun openDetails() = app.clickText("Details", substring = true)

    fun openRename() = app.clickText("Rename", substring = true)

    fun openDelete() = app.clickText("Delete", substring = true)

    fun openNewFolder() = app.clickText("New folder", substring = true)

    fun openSettings() = app.clickText("Settings", substring = true)

    fun awaitDetails() = app.awaitText("Details")

    fun assertDetailsDisplayed() = app.assertTextDisplayed("Details")

    fun awaitDeleteDialog() = app.awaitText("Delete")

    fun awaitCancelButton() = app.awaitText("Cancel")

    fun awaitBatchDeleteConfirmation(count: Int) =
        app.awaitTextContaining("Delete $count items?")

    fun confirmBatchAction() = app.clickTag("confirm-action")

    fun confirmDialog(label: String) = app.clickText(label)

    fun assertOptionsInclude(vararg labels: String) {
        labels.forEach { app.assertTextExists(it, substring = true) }
    }

    private companion object {
        const val ACTIONS_LIST = "actions-list"
    }
}
