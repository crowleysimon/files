package com.crowleysimon.files.ui.screens.settings

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.crowleysimon.files.data.FilesSettings
import com.crowleysimon.files.ui.theme.FilesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rowsRenderAndHorizontalKeysCycleTheSelectedValue() {
        val cycles = mutableListOf<Pair<SettingsId, Boolean>>()
        composeRule.setContent {
            FilesTheme {
                SettingsScreen(
                    settings = FilesSettings(),
                    hasAccess = true,
                    versionName = "1.0",
                    onCycle = { id, forward -> cycles += id to forward },
                    onOpenAccess = {},
                    onOpenStorage = {},
                )
            }
        }

        composeRule.onNodeWithText("Sort: Name", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Order: Ascending", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("settings-list").requestFocus()
        composeRule.onNodeWithTag("settings-list").performKeyInput { pressKey(Key.DirectionRight) }

        composeRule.runOnIdle {
            assertEquals(listOf(SettingsId.SORT to true), cycles)
        }
    }

    @Test
    fun okAndTapsActivateStorageAndAccessRows() {
        var openedAccess = false
        var openedStorage = false
        composeRule.setContent {
            FilesTheme {
                SettingsScreen(
                    settings = FilesSettings(),
                    hasAccess = false,
                    versionName = "1.0",
                    onCycle = { _, _ -> },
                    onOpenAccess = { openedAccess = true },
                    onOpenStorage = { openedStorage = true },
                )
            }
        }

        composeRule.onNodeWithTag("settings-row-ACCESS").performClick()
        composeRule.onNodeWithTag("settings-row-STORAGE").performClick()
        composeRule.runOnIdle {
            assertTrue(openedAccess)
            assertTrue(openedStorage)
        }
    }

    @Test
    fun hintBarShowsHorizontalToggleOnlyOnCycleableRows() {
        val cycles = mutableListOf<SettingsId>()
        composeRule.setContent {
            FilesTheme {
                SettingsScreen(
                    settings = FilesSettings(),
                    hasAccess = true,
                    versionName = "1.0",
                    onCycle = { id, _ -> cycles += id },
                    onOpenAccess = {},
                    onOpenStorage = {},
                )
            }
        }

        composeRule.onNodeWithTag("hint-OK").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Back").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-◀▶").performClick()
        composeRule.runOnIdle { assertEquals(listOf(SettingsId.SORT), cycles) }

        composeRule.onNodeWithTag("settings-list").requestFocus()
        repeat(4) {
            composeRule.onNodeWithTag("settings-list").performKeyInput { pressKey(Key.DirectionDown) }
        }
        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()
    }
}
