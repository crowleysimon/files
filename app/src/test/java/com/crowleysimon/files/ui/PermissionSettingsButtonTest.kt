package com.crowleysimon.files.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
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
 * The permission gate must keep a visible, focusable action even when the
 * configurable hint bar is switched off, so revoking access cannot leave a
 * text-only screen with no way back into system settings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionSettingsButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hintBarOffShowsFocusedSettingsButtonThatOpensOnOk() {
        var opened = false
        composeRule.setContent {
            FilesTheme {
                CompositionLocalProvider(LocalFamilyHintBarStyle provides FamilyHintBarStyle.OFF) {
                    PermissionScreen(hasAccess = false, onOpenSettings = { opened = true })
                }
            }
        }

        composeRule.waitForIdle()
        val button = composeRule.onNodeWithTag("permission-open-settings")
        button.assertExists()
        button.assertTextContains("Open settings")
        button.assertIsFocused()
        button.performKeyInput { pressKey(Key.DirectionCenter) }

        composeRule.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun hintBarOffSettingsButtonAlsoOpensOnEnter() {
        var opened = false
        composeRule.setContent {
            FilesTheme {
                CompositionLocalProvider(LocalFamilyHintBarStyle provides FamilyHintBarStyle.OFF) {
                    PermissionScreen(hasAccess = false, onOpenSettings = { opened = true })
                }
            }
        }

        composeRule.waitForIdle()
        val button = composeRule.onNodeWithTag("permission-open-settings")
        button.requestFocus()
        button.performKeyInput { pressKey(Key.Enter) }

        composeRule.runOnIdle { assertTrue(opened) }
    }
}
