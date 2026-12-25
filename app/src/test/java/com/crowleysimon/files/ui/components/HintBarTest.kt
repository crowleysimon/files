package com.crowleysimon.files.ui.components

import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.testing.robots.screens.HintBarRobot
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
    val screen = ScreenTestHarness()

    private val hintBar = HintBarRobot(screen)

    @Test
    fun hintsRenderAndTapsRunTheirAction() {
        var tapped = 0
        hintBar.show(
            hints = listOf(
                Hint("OK", "Open", onClick = { tapped++ }),
                Hint("#", "Search"),
            ),
        )
        hintBar.assertHintTextDisplayed("Open")
        hintBar.assertHintTextDisplayed("Search")
        hintBar.clickHintText("Open")
        assertEquals(1, tapped)
    }

    @Test
    fun hintsExposeStableTagsForTouchAndHardwareParityTests() {
        var tapped = 0
        hintBar.show(
            hints = listOf(
                Hint("OK", "Open", onClick = { tapped++ }),
                Hint("#", "Search"),
            ),
        )

        hintBar.assertBarDisplayed()
        hintBar.clickHint("OK")
        hintBar.assertHintDisplayed("#")
        assertEquals(1, tapped)
    }
}
