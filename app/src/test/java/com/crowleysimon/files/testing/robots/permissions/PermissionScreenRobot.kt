package com.crowleysimon.files.testing.robots.permissions

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import com.crowleysimon.family.ui.components.FamilyHintBarStyle
import com.crowleysimon.family.ui.components.LocalFamilyHintBarStyle
import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.ui.screens.permission.PermissionScreen
import com.crowleysimon.files.ui.theme.FilesTheme
import org.junit.Assert.assertTrue

/** The permission gate as a user navigates and activates its settings action. */
class PermissionScreenRobot(harness: ScreenTestHarness) : ScreenRobot<ScreenTestHarness>(harness) {
    fun show(
        hasAccess: Boolean = false,
        hintBarStyle: FamilyHintBarStyle? = null,
        onOpenSettings: () -> Unit,
    ) {
        driver.setContent {
            FilesTheme {
                if (hintBarStyle == null) {
                    PermissionScreen(hasAccess = hasAccess, onOpenSettings = onOpenSettings)
                } else {
                    CompositionLocalProvider(LocalFamilyHintBarStyle provides hintBarStyle) {
                        PermissionScreen(hasAccess = hasAccess, onOpenSettings = onOpenSettings)
                    }
                }
            }
        }
    }

    fun showWithoutHintBar(onOpenSettings: () -> Unit) {
        show(hintBarStyle = FamilyHintBarStyle.OFF, onOpenSettings = onOpenSettings)
        waitForIdle()
    }

    fun assertSettingsActionExists() = assertTagExists(SETTINGS_ACTION)

    fun assertSettingsActionLabel() = assertTagTextContains(SETTINGS_ACTION, "Open settings")

    fun assertSettingsActionFocused() = assertTagFocused(SETTINGS_ACTION)

    fun openSettingsWithCall() {
        focusTag(SETTINGS_ACTION)
        pressKey(Key.Call, SETTINGS_ACTION)
    }

    fun openSettingsWithOk() = pressKey(Key.DirectionCenter, SETTINGS_ACTION)

    fun openSettingsWithEnter() {
        focusTag(SETTINGS_ACTION)
        pressKey(Key.Enter, SETTINGS_ACTION)
    }

    /** Exact root rectangles used by the compact-screen layout regression. */
    fun assertStatusAndActionComeFirst() {
        val status = boundsInRootOfText("All files access is not granted.")
        val action = boundsInRoot(SETTINGS_ACTION, displayed = true)
        val rationale = boundsInRootOfText("Why this permission?")
        val hintBar = boundsInRoot(HINT_BAR)

        assertTrue(
            "Access status must come before the rationale, not after it",
            status.bottom <= rationale.top,
        )
        assertTrue(
            "Grant action must come before the rationale, not after it",
            action.bottom <= rationale.top,
        )
        assertTrue(
            "Grant action must not be covered by the pinned hint bar",
            action.bottom <= hintBar.top,
        )
    }

    /** Preserve root focus traversal and the actual vertical scroll axis value. */
    fun assertRationaleIsReachableAndScrollsFromTheKeypad() {
        assertTagFocused(SETTINGS_ACTION)

        pressKey(Key.DirectionDown, ROOT)
        assertTagFocused(RATIONALE)

        val before = verticalScrollValue(RATIONALE)
        pressKey(Key.DirectionDown, RATIONALE)
        waitForIdle()
        val after = verticalScrollValue(RATIONALE)
        assertTrue(
            "D-pad Down must scroll the clipped rationale (was $before, now $after)",
            after > before,
        )

        pressKey(Key.DirectionUp, RATIONALE)
        waitForIdle()
        pressKey(Key.DirectionUp, RATIONALE)
        assertTagFocused(SETTINGS_ACTION)
    }

    private companion object {
        const val ROOT = "<root>"
        const val SETTINGS_ACTION = "permission-open-settings"
        const val RATIONALE = "permission-rationale"
        const val HINT_BAR = "hint-bar"
    }
}
