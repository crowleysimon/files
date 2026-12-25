package com.crowleysimon.files.ui.screens.actions

import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.testing.robots.actions.ActionsRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActionsFlowTest {
    @get:Rule
    val harness = ScreenTestHarness()

    private val robot = ActionsRobot(harness)

    @Test
    fun fileActionsAreNumberedAndCappedAtNine() {
        val actions = buildActions(
            targetPath = "/storage/a.txt",
            isDirectory = false,
            isRoot = false,
            selection = emptyList(),
            picker = false,
        )
        assertTrue(actions.size <= 9)
        assertEquals(ActionId.OPEN, actions.first().id)
        assertTrue(actions.any { it.id == ActionId.SHARE })
        assertTrue(actions.any { it.id == ActionId.DELETE })
    }

    @Test
    fun fileActionsIncludeSettingsAsNinthItem() {
        val actions = buildActions(
            targetPath = "/storage/a.txt",
            isDirectory = false,
            isRoot = false,
            selection = emptyList(),
            picker = false,
        )
        assertEquals(9, actions.size)
        assertEquals(ActionId.SETTINGS, actions[8].id)
    }

    @Test
    fun storageRootsNeverExposeMutatingActions() {
        val actions = buildActions(
            targetPath = "/storage/emulated/0",
            isDirectory = true,
            isRoot = true,
            selection = emptyList(),
            picker = false,
        )
        assertTrue(actions.any { it.id == ActionId.OPEN_FOLDER })
        assertFalse(actions.any { it.id == ActionId.DELETE })
        assertFalse(actions.any { it.id == ActionId.RENAME })
        assertFalse(actions.any { it.id == ActionId.MOVE })
    }

    @Test
    fun pickerNeverOffersToDeliverAFolder() {
        val actions = buildActions(
            targetPath = "/storage/Documents",
            isDirectory = true,
            isRoot = false,
            selection = emptyList(),
            picker = true,
        )
        assertTrue(actions.any { it.id == ActionId.OPEN_FOLDER })
        assertFalse(actions.any { it.id == ActionId.SELECT })
    }

    @Test
    fun pickerHidesManagementActions() {
        val actions = buildActions(
            targetPath = "/storage/a.txt",
            isDirectory = false,
            isRoot = false,
            selection = emptyList(),
            picker = true,
        )
        assertTrue(actions.any { it.id == ActionId.SELECT })
        assertFalse(actions.any { it.id == ActionId.RENAME })
        assertFalse(actions.any { it.id == ActionId.DELETE })
    }

    @Test
    fun numberShortcutRunsTheMatchingAction() {
        var ran: ActionId? = null
        robot.show(
            items = listOf(
                ActionItem(ActionId.OPEN, com.crowleysimon.files.R.string.action_open),
                ActionItem(ActionId.SHARE, com.crowleysimon.files.R.string.action_share),
            ),
            onAction = { ran = it },
        )
        robot.runSecondActionShortcut()
        assertEquals(ActionId.SHARE, robot.readSelected { ran })
    }

    @Test
    fun okRunsSelectedActionAndHintBarIsHidden() {
        var ran: ActionId? = null
        robot.show(
            items = listOf(
                ActionItem(ActionId.OPEN, com.crowleysimon.files.R.string.action_open),
                ActionItem(ActionId.SHARE, com.crowleysimon.files.R.string.action_share),
            ),
            onAction = { ran = it },
        )

        robot.assertHintBarAbsent()
        robot.runSelectedAction()
        assertEquals(ActionId.OPEN, robot.readSelected { ran })
    }
}
