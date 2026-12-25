package com.crowleysimon.files.ui.screens.settings

import com.crowleysimon.files.data.FilesSettings
import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.testing.robots.screens.SettingsScreenRobot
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
    val screen = ScreenTestHarness()

    private val settings = SettingsScreenRobot(screen)

    @Test
    fun rowsRenderAndHorizontalKeysCycleTheSelectedValue() {
        val cycles = mutableListOf<Pair<SettingsId, Boolean>>()
        settings.show(
            settings = FilesSettings(),
            hasAccess = true,
            versionName = "1.0",
            onCycle = { id, forward -> cycles += id to forward },
            onOpenAccess = {},
            onOpenStorage = {},
        )

        settings.assertInitialSortAndOrderDisplayed()
        settings.focusList()
        settings.cycleSelectedForwardWithKeyboard()

        screen.runOnIdle {
            assertEquals(listOf(SettingsId.SORT to true), cycles)
        }
    }

    @Test
    fun okAndTapsActivateStorageAndAccessRows() {
        var openedAccess = false
        var openedStorage = false
        settings.show(
            settings = FilesSettings(),
            hasAccess = false,
            versionName = "1.0",
            onCycle = { _, _ -> },
            onOpenAccess = { openedAccess = true },
            onOpenStorage = { openedStorage = true },
        )

        settings.openAccess()
        settings.openStorage()
        screen.runOnIdle {
            assertTrue(openedAccess)
            assertTrue(openedStorage)
        }
    }

    @Test
    fun hintBarShowsHorizontalToggleOnlyOnCycleableRows() {
        val cycles = mutableListOf<SettingsId>()
        settings.show(
            settings = FilesSettings(),
            hasAccess = true,
            versionName = "1.0",
            onCycle = { id, _ -> cycles += id },
            onOpenAccess = {},
            onOpenStorage = {},
        )

        settings.assertOkAndBackHintsAbsent()
        settings.clickHorizontalToggleHint()
        screen.runOnIdle { assertEquals(listOf(SettingsId.SORT), cycles) }

        settings.focusList()
        repeat(4) {
            settings.moveSelectionDown()
        }
        settings.assertHintBarAbsent()
    }
}
