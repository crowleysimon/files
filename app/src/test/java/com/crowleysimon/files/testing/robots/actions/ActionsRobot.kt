package com.crowleysimon.files.testing.robots.actions

import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.ui.screens.actions.ActionId
import com.crowleysimon.files.ui.screens.actions.ActionItem
import com.crowleysimon.files.ui.screens.actions.ActionsScreen
import com.crowleysimon.files.ui.theme.FilesTheme

class ActionsRobot(harness: ScreenTestHarness) : ScreenRobot<ScreenTestHarness>(harness) {
    fun show(items: List<ActionItem>, onAction: (ActionId) -> Unit) {
        driver.setContent {
            FilesTheme { ActionsScreen(items = items, onAction = onAction) }
        }
    }

    fun runSecondActionShortcut() {
        focusActions()
        pressKey(androidx.compose.ui.input.key.Key.Two, "actions-list")
    }

    fun runSelectedAction() {
        focusActions()
        pressKey(androidx.compose.ui.input.key.Key.DirectionCenter, "actions-list")
    }

    fun focusActions() = focusTag("actions-list")

    fun assertHintBarAbsent() = assertTagAbsent("hint-bar")

    fun <T> readSelected(value: () -> T): T = runOnIdle(value)
}
