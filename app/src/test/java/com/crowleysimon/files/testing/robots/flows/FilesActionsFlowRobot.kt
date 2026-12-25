package com.crowleysimon.files.testing.robots.flows

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot

/** The numbered Actions surface opened by the hardware star key. */
class FilesActionsFlowRobot(app: FilesActivityRobot) : ScreenRobot<FilesActivityRobot>(app) {
    fun openWithStar() {
        driver.dispatchHardware(KeyEvent.KEYCODE_STAR)
        awaitText("Actions")
    }

    fun openWithStarAwaitingList() {
        driver.dispatchHardware(KeyEvent.KEYCODE_STAR)
        awaitTag(ACTIONS_LIST)
    }

    fun focusList() = focusTag(ACTIONS_LIST)

    fun chooseShare() = pressKey(Key.Two, ACTIONS_LIST)

    fun chooseRename() = pressKey(Key.Three, ACTIONS_LIST)

    fun chooseStorage() = pressKey(Key.Four, ACTIONS_LIST)

    fun chooseSettings() = pressKey(Key.Five, ACTIONS_LIST)

    fun chooseNewFolder() = pressKey(Key.Seven, ACTIONS_LIST)

    fun chooseDelete() = pressKey(Key.Seven, ACTIONS_LIST)

    fun chooseDetails() = pressKey(Key.Eight, ACTIONS_LIST)

    fun confirmAction() = clickTag("confirm-action")

    fun assertListAbsent() = assertTagAbsent(ACTIONS_LIST)

    private companion object {
        const val ACTIONS_LIST = "actions-list"
    }
}
