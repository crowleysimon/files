package com.crowleysimon.files.testing.robots.screens

import androidx.compose.runtime.Composable
import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.family.ui.components.HintBar
import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.testing.robots.ScreenTestHarness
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

/** Touch and hardware-hint interactions exposed by the shared hint bar. */
class HintBarRobot(harness: ScreenTestHarness) : ScreenRobot<ScreenTestHarness>(harness) {
    fun show(hints: List<Hint>) {
        driver.setContent {
            FilesTheme {
                HintBar(hints = hints)
            }
        }
    }

    fun assertHintTextDisplayed(text: String) = assertTextDisplayed(text)

    fun clickHintText(text: String) = clickText(text)

    fun assertBarDisplayed() = assertTagDisplayed(HINT_BAR)

    fun clickHint(hint: String) {
        assertTagDisplayed(hintTag(hint))
        clickTag(hintTag(hint))
    }

    fun assertHintDisplayed(hint: String) = assertTagDisplayed(hintTag(hint))

    private fun hintTag(hint: String) = "hint-$hint"

    private companion object {
        const val HINT_BAR = "hint-bar"
    }
}

/** Screen fixtures that verify whether the hint bar is pinned or absent. */
class HintBarPlacementRobot(harness: ScreenTestHarness) : ScreenRobot<ScreenTestHarness>(harness) {
    fun showEmptyDestination() = showContent {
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

    fun showPermissionScreen() = showContent {
        PermissionScreen(hasAccess = false, onOpenSettings = {})
    }

    fun showRunningOperation() = showContent {
        OperationScreen(
            state = OperationState.Running(current = "a.txt", done = 0, total = 1),
            move = false,
            deleting = false,
            onCancel = {},
            onDone = {},
        )
    }

    fun showLoadingDetails() = showContent {
        DetailsScreen(state = DetailsState.Loading)
    }

    fun showDetailsNotFound() = showContent {
        DetailsScreen(state = DetailsState.NotFound)
    }

    fun showLoadingStorage() = showContent {
        StorageScreen(usage = emptyList(), loading = true)
    }

    fun showEmptyActions() = showContent {
        ActionsScreen(items = emptyList(), onAction = {})
    }

    fun assertBarAbsent() = assertTagAbsent(HINT_BAR)

    /** Retain the original un-clipped Dp bounds comparison and exact tolerance. */
    fun assertPinnedToBottom() {
        val root = rootBounds()
        val bar = tagBounds(HINT_BAR)
        assertEquals(root.bottom.value, bar.bottom.value, 1f)
    }

    private fun showContent(content: @Composable () -> Unit) {
        driver.setContent {
            FilesTheme(content = content)
        }
    }

    private companion object {
        const val HINT_BAR = "hint-bar"
    }
}
