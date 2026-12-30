package com.crowleysimon.files.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.crowleysimon.family.ui.components.FamilyHintBarStyle
import com.crowleysimon.family.ui.components.LocalFamilyHintBarStyle
import com.crowleysimon.files.ui.screens.permission.PermissionScreen
import com.crowleysimon.files.ui.theme.FilesTheme
import org.junit.Assert.assertTrue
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
 * Robolectric lays text out with compressed glyph metrics, so a plain
 * [assertIsDisplayed] also passes for the old prose-first order. The vertical
 * order assertions below are what prove the status and action were moved above
 * the rationale and out from under the hint bar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionScreenCompactLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun showGate() {
        composeRule.setContent {
            FilesTheme {
                PermissionScreen(hasAccess = false, onOpenSettings = {})
            }
        }
        composeRule.waitForIdle()
    }

    private fun assertStatusAndActionComeFirst() {
        val status = composeRule.onNodeWithText("All files access is not granted.")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val action = composeRule.onNodeWithTag("permission-open-settings")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val rationale = composeRule.onNodeWithText("Why this permission?")
            .fetchSemanticsNode()
        val hintBar = composeRule.onNodeWithTag("hint-bar").fetchSemanticsNode()

        assertTrue(
            "Access status must come before the rationale, not after it",
            status.boundsInRoot.bottom <= rationale.boundsInRoot.top,
        )
        assertTrue(
            "Grant action must come before the rationale, not after it",
            action.boundsInRoot.bottom <= rationale.boundsInRoot.top,
        )
        assertTrue(
            "Grant action must not be covered by the pinned hint bar",
            action.boundsInRoot.bottom <= hintBar.boundsInRoot.top,
        )
    }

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
        composeRule.setContent {
            FilesTheme {
                CompositionLocalProvider(LocalFamilyHintBarStyle provides FamilyHintBarStyle.OFF) {
                    PermissionScreen(hasAccess = false, onOpenSettings = {})
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun rationaleScrollValue(): Float =
        composeRule.onNodeWithTag("permission-rationale")
            .fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange]
            .value()

    private fun assertRationaleIsReachableAndScrollsFromTheKeypad() {
        composeRule.onNodeWithTag("permission-open-settings").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithTag("permission-rationale").assertIsFocused()

        val before = rationaleScrollValue()
        composeRule.onNodeWithTag("permission-rationale").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        composeRule.waitForIdle()
        val after = rationaleScrollValue()
        assertTrue(
            "D-pad Down must scroll the clipped rationale (was $before, now $after)",
            after > before,
        )

        composeRule.onNodeWithTag("permission-rationale").performKeyInput {
            pressKey(Key.DirectionUp)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("permission-rationale").performKeyInput {
            pressKey(Key.DirectionUp)
        }
        composeRule.onNodeWithTag("permission-open-settings").assertIsFocused()
    }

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
