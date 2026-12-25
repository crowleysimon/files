package com.crowleysimon.files.ui

import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.testing.robots.permissions.PermissionScreenRobot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * On narrow, short screens the access status and the action that fixes it must
 * be visible before the explanatory prose, otherwise the gate hides the only
 * way to grant access below the fold (and behind the pinned hint bar).
 *
 * Robolectric lays text out with compressed glyph metrics, so a plain displayed
 * assertion also passes for the old prose-first order. The vertical
 * order assertions below are what prove the status and action were moved above
 * the rationale and out from under the hint bar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionScreenCompactLayoutTest {
    @get:Rule
    val screen = ScreenTestHarness()

    private val permission = PermissionScreenRobot(screen)

    private fun showGate() {
        permission.show(onOpenSettings = {})
        permission.waitForIdle()
    }

    private fun assertStatusAndActionComeFirst() = permission.assertStatusAndActionComeFirst()

    @Test
    @Config(qualifiers = "w200dp-h360dp")
    fun statusAndActionAreVisibleWithoutScrollingAt200dpWide() {
        showGate()

        assertStatusAndActionComeFirst()
    }

    @Test
    @Config(qualifiers = "w270dp-h360dp")
    fun statusAndActionAreVisibleWithoutScrollingAt270dpWide() {
        showGate()

        assertStatusAndActionComeFirst()
    }

    /**
     * The hint bar can be off, so the keypad alone must be able to leave the
     * grant action, reach the clipped rationale, and scroll it into view.
     */
    private fun showGateWithoutHintBar() {
        permission.showWithoutHintBar(onOpenSettings = {})
    }

    private fun assertRationaleIsReachableAndScrollsFromTheKeypad() =
        permission.assertRationaleIsReachableAndScrollsFromTheKeypad()

    @Test
    @Config(qualifiers = "w200dp-h360dp")
    fun rationaleIsReachableAndScrollsFromTheKeypadAt200dpWide() {
        showGateWithoutHintBar()

        assertRationaleIsReachableAndScrollsFromTheKeypad()
    }

    @Test
    @Config(qualifiers = "w270dp-h360dp")
    fun rationaleIsReachableAndScrollsFromTheKeypadAt270dpWide() {
        showGateWithoutHintBar()

        assertRationaleIsReachableAndScrollsFromTheKeypad()
    }
}
