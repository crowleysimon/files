package com.crowleysimon.files.ui

import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.testing.robots.permissions.PermissionScreenRobot
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionFlowTest {
    @get:Rule
    val screen = ScreenTestHarness()

    private val permission = PermissionScreenRobot(screen)

    @Test
    fun callOpensTheAllFilesAccessSettings() {
        var opened = false
        permission.show(onOpenSettings = { opened = true })

        permission.assertSettingsActionLabel()
        permission.openSettingsWithCall()

        screen.runOnIdle { assertTrue(opened) }
    }
}
