package com.crowleysimon.files.ui.components

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.crowleysimon.files.ui.screens.actions.ActionsScreen
import com.crowleysimon.files.ui.screens.destination.DestinationScreen
import com.crowleysimon.files.ui.screens.details.DetailsScreen
import com.crowleysimon.files.ui.screens.details.DetailsState
import com.crowleysimon.files.ui.screens.operation.OperationScreen
import com.crowleysimon.files.ui.screens.operation.OperationState
import com.crowleysimon.files.ui.screens.permission.PermissionScreen
import com.crowleysimon.files.ui.screens.storage.StorageScreen
import com.crowleysimon.files.ui.theme.FilesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HintBarPlacementTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun destinationEmptyKeepsTheHintBarAtTheBottom() {
        composeRule.setContent {
            FilesTheme {
                DestinationScreen(
                    currentPath = "/storage/emulated/0",
                    folders = emptyList(),
                    refused = false,
                    error = null,
                    move = false,
                    onOpenFolder = {},
                    onChooseHere = {},
                    onNewFolder = {},
                    onGoUp = { false },
                    onExit = {},
                )
            }
        }
        assertPinned()
    }

    @Test
    fun permissionScreenKeepsTheHintBarAtTheBottom() {
        composeRule.setContent {
            FilesTheme { PermissionScreen(hasAccess = false, onOpenSettings = {}) }
        }
        assertPinned()
    }

    @Test
    fun operationRunningKeepsTheHintBarAtTheBottom() {
        composeRule.setContent {
            FilesTheme {
                OperationScreen(
                    state = OperationState.Running(current = "a.txt", done = 0, total = 1),
                    move = false,
                    deleting = false,
                    onCancel = {},
                    onDone = {},
                )
            }
        }
        assertPinned()
    }

    @Test
    fun readOnlyAndSelfEvidentScreensHideTheHintBar() {
        composeRule.setContent {
            FilesTheme { DetailsScreen(state = DetailsState.Loading) }
        }
        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()
    }

    @Test
    fun detailsNotFoundHidesTheHintBar() {
        composeRule.setContent {
            FilesTheme { DetailsScreen(state = DetailsState.NotFound) }
        }
        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()
    }

    @Test
    fun storageLoadingHidesTheHintBar() {
        composeRule.setContent {
            FilesTheme { StorageScreen(usage = emptyList(), loading = true) }
        }
        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()
    }

    @Test
    fun actionsEmptyHidesTheHintBar() {
        composeRule.setContent {
            FilesTheme { ActionsScreen(items = emptyList(), onAction = {}) }
        }
        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()
    }

    private fun assertPinned() {
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        val bar = composeRule.onNodeWithTag("hint-bar").getUnclippedBoundsInRoot()
        assertEquals(root.bottom.value, bar.bottom.value, 1f)
    }
}
