package com.crowleysimon.files.testing.robots.screens

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.data.FilesSettings
import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.ui.screens.settings.SettingsId
import com.crowleysimon.files.ui.screens.settings.SettingsScreen
import com.crowleysimon.files.ui.theme.FilesTheme

/** Settings rows, keyboard cycling, and actions available on the focused row. */
class SettingsScreenRobot(harness: ScreenTestHarness) : ScreenRobot<ScreenTestHarness>(harness) {
    fun show(
        settings: FilesSettings,
        hasAccess: Boolean,
        versionName: String,
        onCycle: (SettingsId, forward: Boolean) -> Unit,
        onOpenAccess: () -> Unit,
        onOpenStorage: () -> Unit,
    ) {
        driver.setContent {
            FilesTheme {
                SettingsScreen(
                    settings = settings,
                    hasAccess = hasAccess,
                    versionName = versionName,
                    onCycle = onCycle,
                    onOpenAccess = onOpenAccess,
                    onOpenStorage = onOpenStorage,
                )
            }
        }
    }

    fun assertInitialSortAndOrderDisplayed() {
        assertTextDisplayed("Sort: Name", substring = true)
        assertTextDisplayed("Order: Ascending", substring = true)
    }

    fun focusList() = focusTag(SETTINGS_LIST)

    fun cycleSelectedForwardWithKeyboard() = pressKey(Key.DirectionRight, SETTINGS_LIST)

    fun moveSelectionDown() = pressKey(Key.DirectionDown, SETTINGS_LIST)

    fun openAccess() = clickTag("settings-row-ACCESS")

    fun openStorage() = clickTag("settings-row-STORAGE")

    fun assertOkAndBackHintsAbsent() {
        assertTagAbsent("hint-OK")
        assertTagAbsent("hint-Back")
    }

    fun clickHorizontalToggleHint() = clickTag("hint-◀▶")

    fun assertHintBarAbsent() = assertTagAbsent("hint-bar")

    private companion object {
        const val SETTINGS_LIST = "settings-list"
    }
}
