package com.crowleysimon.files.ui

import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.testing.robots.permissions.PermissionScreenRobot
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The permission gate must keep a visible, focusable action even when the
 * configurable hint bar is switched off, so revoking access cannot leave a
 * text-only screen with no way back into system settings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionSettingsButtonTest {
    @get:Rule
    val screen = ScreenTestHarness()

    private val permission = PermissionScreenRobot(screen)

    @Test
    fun hintBarOffShowsFocusedSettingsButtonThatOpensOnOk() {
        var opened = false
        permission.showWithoutHintBar(onOpenSettings = { opened = true })

        permission.assertSettingsActionExists()
        permission.assertSettingsActionLabel()
        permission.assertSettingsActionFocused()
        permission.openSettingsWithOk()

        screen.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun hintBarOffSettingsButtonAlsoOpensOnEnter() {
        var opened = false
        permission.showWithoutHintBar(onOpenSettings = { opened = true })

        permission.openSettingsWithEnter()

        screen.runOnIdle { assertTrue(opened) }
    }
}
