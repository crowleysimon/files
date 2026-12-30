package com.crowleysimon.files.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.crowleysimon.files.ui.screens.permission.PermissionScreen
import com.crowleysimon.files.ui.theme.FilesTheme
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
    val composeRule = createComposeRule()

    @Test
    fun callOpensTheAllFilesAccessSettings() {
        var opened = false
        composeRule.setContent {
            FilesTheme {
                PermissionScreen(hasAccess = false, onOpenSettings = { opened = true })
            }
        }

        val button = composeRule.onNodeWithTag("permission-open-settings")
        button.assertTextContains("Open settings")
        button.requestFocus()
        button.performKeyInput { pressKey(Key.Call) }

        composeRule.runOnIdle { assertTrue(opened) }
    }
}
