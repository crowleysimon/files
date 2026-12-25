package com.crowleysimon.files.testing.robots.screens

import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.ui.screens.details.DetailsScreen
import com.crowleysimon.files.ui.screens.details.DetailsState
import com.crowleysimon.files.ui.theme.FilesTheme
import java.time.Clock

/** Read-only file details and the rows a user can inspect. */
class DetailsScreenRobot(harness: ScreenTestHarness) : ScreenRobot<ScreenTestHarness>(harness) {
    fun show(state: DetailsState) {
        driver.setContent {
            FilesTheme {
                DetailsScreen(state = state)
            }
        }
    }

    fun show(state: DetailsState, clock: Clock) {
        driver.setContent {
            FilesTheme {
                DetailsScreen(state = state, clock = clock)
            }
        }
    }

    fun assertNameAndPathDisplayed(name: String, path: String) {
        assertTextDisplayed(name)
        assertTextDisplayed(path)
        assertTextDisplayed("Name")
        assertTextDisplayed("Path")
    }

    fun assertHintBarAbsent() = assertTagAbsent("hint-bar")
}
