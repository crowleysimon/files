package com.crowleysimon.files.ui.screens.destination

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.crowleysimon.family.ui.components.FamilyHintBarStyle
import com.crowleysimon.family.ui.components.LocalFamilyHintBarStyle
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.domain.FileEntry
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
class DestinationScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun hintBarOffShowsFocusableChooseAndNewFolderActionsInAnEmptyDestination() {
        var move by mutableStateOf(false)
        var chosen = 0
        var created = 0
        composeRule.setContent {
            FilesTheme {
                CompositionLocalProvider(LocalFamilyHintBarStyle provides FamilyHintBarStyle.OFF) {
                    DestinationScreen(
                        currentPath = "/storage/empty",
                        folders = emptyList(),
                        refused = false,
                        error = null,
                        move = move,
                        onOpenFolder = {},
                        onChooseHere = { chosen++ },
                        onNewFolder = { created++ },
                        onGoUp = { false },
                        onExit = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()
        composeRule.onNodeWithText("Copy here").assertIsDisplayed()
        composeRule.onNodeWithText("New folder").assertIsDisplayed()

        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.onNodeWithTag("destination-list").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.runOnIdle { assertEquals(1, chosen) }

        composeRule.onNodeWithTag("destination-list").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        composeRule.onNodeWithTag("destination-list").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.runOnIdle { assertEquals(1, created) }

        composeRule.runOnIdle { move = true }
        composeRule.onNodeWithText("Move here").assertIsDisplayed()
    }

    @Test
    fun refusedDestinationDropsTheCompletionActionAndEveryShownHintStaysTappable() {
        var chosen = 0
        var created = 0
        var wentUp = 0
        composeRule.setContent {
            FilesTheme {
                DestinationScreen(
                    currentPath = "/storage/child",
                    folders = emptyList(),
                    refused = true,
                    error = null,
                    move = false,
                    onOpenFolder = {},
                    onChooseHere = { chosen++ },
                    onNewFolder = { created++ },
                    onGoUp = {
                        wentUp++
                        true
                    },
                    onExit = {},
                )
            }
        }

        // The completion action is not offered, so neither the row nor the
        // Call hint may keep advertising it.
        composeRule.onNodeWithText("Copy here").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-Call").assertDoesNotExist()

        val hints = displayedHints()
        assertTrue("expected at least the New folder hint", hints.isNotEmpty())
        hints.forEach { hint ->
            assertTrue(
                "hint ${hint.config[SemanticsProperties.TestTag]} is inert",
                hint.config.contains(SemanticsActions.OnClick) &&
                    !hint.config.contains(SemanticsProperties.Disabled),
            )
        }

        // New folder is now the first row, so OK reaches the surviving action.
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.onNodeWithTag("destination-list").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.runOnIdle {
            assertEquals(0, chosen)
            assertEquals(1, created)
        }

        // Back still goes up from the refused destination.
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.runOnIdle { assertEquals(1, wentUp) }
    }

    @Test
    fun changingFolderResetsFocusToTopRow() {
        var currentPath by mutableStateOf("/storage/a")
        var folders by mutableStateOf(
            listOf(
                folder("/storage/a/sub", "sub"),
                folder("/storage/a/other", "other"),
            ),
        )
        var chosen = 0
        val opened = mutableListOf<String>()
        composeRule.setContent {
            FilesTheme {
                DestinationScreen(
                    currentPath = currentPath,
                    folders = folders,
                    refused = false,
                    error = null,
                    move = false,
                    onOpenFolder = { opened += it },
                    onChooseHere = { chosen++ },
                    onNewFolder = {},
                    onGoUp = { false },
                    onExit = {},
                )
            }
        }

        // Move focus down twice to index 2 (first subfolder).
        composeRule.onNodeWithTag("destination-list").requestFocus()
        composeRule.onNodeWithTag("destination-list").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        composeRule.onNodeWithTag("destination-list").performKeyInput {
            pressKey(Key.DirectionDown)
        }

        // Navigate into the subfolder with 2 child subfolders.
        composeRule.runOnIdle {
            currentPath = "/storage/a/sub"
            folders = listOf(
                folder("/storage/a/sub/child1", "child1"),
                folder("/storage/a/sub/child2", "child2"),
            )
        }

        // Confirming should invoke onChooseHere (row 0), not open child1 (row 2).
        composeRule.onNodeWithTag("destination-list").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.runOnIdle {
            assertEquals(1, chosen)
            assertTrue(opened.isEmpty())
        }
    }

    private fun folder(path: String, name: String) = FileEntry(
        path = path,
        name = name,
        isDirectory = true,
        size = 0L,
        modifiedAt = 0L,
        addedAt = 0L,
        mimeType = "",
        isHidden = false,
    )

    @Test
    fun listingFailureIsNotAParentRefusalOrAnEmptyFolder() {
        composeRule.setContent {
            FilesTheme {
                DestinationScreen(
                    currentPath = "/storage/child", folders = emptyList(), refused = true,
                    error = null, listingError = ListingError.Unreadable, move = false,
                    onOpenFolder = {}, onChooseHere = {}, onNewFolder = {},
                    onGoUp = { false }, onExit = {},
                )
            }
        }

        composeRule.onNodeWithText("This folder cannot be read").assertIsDisplayed()
        composeRule.onNodeWithText("No folders here").assertDoesNotExist()
        composeRule.onNodeWithText("A folder cannot be copied into itself").assertDoesNotExist()
    }

    private fun displayedHints(): List<SemanticsNode> {
        val hints = mutableListOf<SemanticsNode>()

        fun collect(node: SemanticsNode) {
            val tag = if (node.config.contains(SemanticsProperties.TestTag)) {
                node.config[SemanticsProperties.TestTag]
            } else {
                null
            }
            // "hint-bar" is the dock itself; the chips are "hint-<key>".
            if (tag != null && tag.startsWith("hint-") && tag != "hint-bar") hints += node
            node.children.forEach(::collect)
        }

        collect(composeRule.onNodeWithTag("hint-bar").fetchSemanticsNode())
        return hints
    }
}
