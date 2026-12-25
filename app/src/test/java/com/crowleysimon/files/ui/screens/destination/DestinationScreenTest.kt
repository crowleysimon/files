package com.crowleysimon.files.ui.screens.destination

import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.testing.robots.ComponentActivityHarness
import com.crowleysimon.files.testing.robots.destination.DestinationRobot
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
    val harness = ComponentActivityHarness()

    private val robot = DestinationRobot(harness)

    @Test
    fun hintBarOffShowsFocusableChooseAndNewFolderActionsInAnEmptyDestination() {
        var chosen = 0
        var created = 0
        robot.showEmptyDestination(
            path = "/storage/empty",
            refused = false,
            moveEnabled = false,
            hintBarOff = true,
            onChoose = { chosen++ },
            onCreate = { created++ },
            onGoUp = { false },
        )

        robot.assertHintBarAbsent()
        robot.assertCopyAndNewFolderDisplayed()

        robot.focusRows()
        robot.confirmRow()
        robot.runOnIdle { assertEquals(1, chosen) }

        robot.moveDown()
        robot.confirmRow()
        robot.runOnIdle { assertEquals(1, created) }

        robot.showMove()
        robot.assertMoveDisplayed()
    }

    @Test
    fun refusedDestinationDropsTheCompletionActionAndEveryShownHintStaysTappable() {
        var chosen = 0
        var created = 0
        var wentUp = 0
        robot.showEmptyDestination(
            path = "/storage/child",
            refused = true,
            moveEnabled = false,
            hintBarOff = false,
            onChoose = { chosen++ },
            onCreate = { created++ },
            onGoUp = {
                wentUp++
                true
            },
        )

        // Neither the missing completion action nor its Call hint is retained.
        robot.assertCompletionUnavailable()
        robot.assertEveryShownHintIsEnabled()

        // New folder becomes the first row, so OK reaches the surviving action.
        robot.focusRows()
        robot.confirmRow()
        robot.runOnIdle {
            assertEquals(0, chosen)
            assertEquals(1, created)
        }

        // Back still goes up from the refused destination.
        robot.back()
        robot.runOnIdle { assertEquals(1, wentUp) }
    }

    @Test
    fun changingFolderResetsFocusToTopRow() {
        var chosen = 0
        val opened = mutableListOf<String>()
        robot.showFolders(
            root = "/storage/a",
            initial = listOf(
                folder("/storage/a/sub", "sub"),
                folder("/storage/a/other", "other"),
            ),
            onOpen = { opened += it },
            onChoose = { chosen++ },
        )

        // Move focus down twice to index 2 (first subfolder).
        robot.focusRows()
        robot.moveDown()
        robot.moveDown()

        // Navigate into the subfolder with 2 child subfolders.
        robot.navigate(
            path = "/storage/a/sub",
            children = listOf(
                folder("/storage/a/sub/child1", "child1"),
                folder("/storage/a/sub/child2", "child2"),
            ),
        )

        // Confirming still chooses the first row after focus resets.
        robot.confirmRow()
        robot.runOnIdle {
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
        robot.showUnreadableDestination()
        robot.assertUnreadableFolder()
    }
}
