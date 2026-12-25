package com.crowleysimon.files.testing.robots.destination

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import com.crowleysimon.family.ui.components.FamilyHintBarStyle
import com.crowleysimon.family.ui.components.LocalFamilyHintBarStyle
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.testing.robots.ComponentActivityHarness
import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.ui.screens.destination.DestinationScreen
import com.crowleysimon.files.ui.theme.FilesTheme

/** Real destination composition, focus paths, and enabled-hint semantics. */
class DestinationRobot(
    private val harness: ComponentActivityHarness,
) : ScreenRobot<ComponentActivityHarness>(harness) {
    private var move by mutableStateOf(false)
    private var currentPath by mutableStateOf("")
    private var folders by mutableStateOf(emptyList<FileEntry>())

    fun showEmptyDestination(
        path: String,
        refused: Boolean,
        moveEnabled: Boolean,
        hintBarOff: Boolean,
        onChoose: () -> Unit,
        onCreate: () -> Unit,
        onGoUp: () -> Boolean,
    ) {
        move = moveEnabled
        harness.setContent {
            val destination: @Composable () -> Unit = {
                DestinationScreen(
                    currentPath = path,
                    folders = emptyList(),
                    refused = refused,
                    error = null,
                    move = move,
                    onOpenFolder = {},
                    onChooseHere = onChoose,
                    onNewFolder = onCreate,
                    onGoUp = onGoUp,
                    onExit = {},
                )
            }
            FilesTheme {
                if (hintBarOff) {
                    CompositionLocalProvider(LocalFamilyHintBarStyle provides FamilyHintBarStyle.OFF) {
                        destination()
                    }
                } else {
                    destination()
                }
            }
        }
    }

    fun navigate(path: String, children: List<FileEntry>) {
        runOnIdle {
            currentPath = path
            folders = children
        }
    }

    fun showFolders(
        root: String,
        initial: List<FileEntry>,
        onOpen: (String) -> Unit,
        onChoose: () -> Unit,
    ) {
        currentPath = root
        folders = initial
        harness.setContent {
            FilesTheme {
                DestinationScreen(
                    currentPath = currentPath,
                    folders = folders,
                    refused = false,
                    error = null,
                    move = false,
                    onOpenFolder = onOpen,
                    onChooseHere = onChoose,
                    onNewFolder = {},
                    onGoUp = { false },
                    onExit = {},
                )
            }
        }
    }

    fun showUnreadableDestination() {
        harness.setContent {
            FilesTheme {
                DestinationScreen(
                    currentPath = "/storage/child", folders = emptyList(), refused = true,
                    error = null, listingError = ListingError.Unreadable, move = false,
                    onOpenFolder = {}, onChooseHere = {}, onNewFolder = {},
                    onGoUp = { false }, onExit = {},
                )
            }
        }
    }

    fun assertCopyAndNewFolderDisplayed() {
        assertTextDisplayed("Copy here")
        assertTextDisplayed("New folder")
    }

    fun assertMoveDisplayed() = assertTextDisplayed("Move here")

    fun assertCompletionUnavailable() {
        assertTextAbsent("Copy here")
        assertTagAbsent("hint-Call")
    }

    fun assertEveryShownHintIsEnabled() = assertEnabledHintChips()

    fun focusRows() = focusTag("destination-list")

    fun confirmRow() = pressKey(Key.DirectionCenter, "destination-list")

    fun moveDown() = pressKey(Key.DirectionDown, "destination-list")

    fun assertHintBarAbsent() = assertTagAbsent("hint-bar")

    fun back() = harness.back()

    fun showMove() { runOnIdle { move = true } }

    fun assertUnreadableFolder() {
        assertTextDisplayed("This folder cannot be read")
        assertTextAbsent("No folders here")
        assertTextAbsent("A folder cannot be copied into itself")
    }
}
