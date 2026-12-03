package com.crowleysimon.files.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.family.ui.components.HintBar
import com.crowleysimon.files.ui.theme.FilesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HintBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hintsRenderAndTapsRunTheirAction() {
        var tapped = 0
        composeRule.setContent {
            FilesTheme {
                HintBar(
                    hints = listOf(
                        Hint("OK", "Open", onClick = { tapped++ }),
                        Hint("#", "Search"),
                    ),
                )
            }
        }
        composeRule.onNodeWithText("Open").assertIsDisplayed()
        composeRule.onNodeWithText("Search").assertIsDisplayed()
        composeRule.onNodeWithText("Open").performClick()
        assertEquals(1, tapped)
    }

    @Test
    fun hintsExposeStableTagsForTouchAndHardwareParityTests() {
        var tapped = 0
        composeRule.setContent {
            FilesTheme {
                HintBar(
                    hints = listOf(
                        Hint("OK", "Open", onClick = { tapped++ }),
                        Hint("#", "Search"),
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("hint-bar").assertIsDisplayed()
        composeRule.onNodeWithTag("hint-OK").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("hint-#").assertIsDisplayed()
        assertEquals(1, tapped)
    }
}
