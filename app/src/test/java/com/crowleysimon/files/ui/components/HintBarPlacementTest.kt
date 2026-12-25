package com.crowleysimon.files.ui.components

import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.testing.robots.screens.HintBarPlacementRobot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HintBarPlacementTest {
    @get:Rule
    val screen = ScreenTestHarness()

    private val hintBar = HintBarPlacementRobot(screen)

    @Test
    fun destinationEmptyKeepsTheHintBarAtTheBottom() {
        hintBar.showEmptyDestination()
        hintBar.assertPinnedToBottom()
    }

    @Test
    fun permissionScreenKeepsTheHintBarAtTheBottom() {
        hintBar.showPermissionScreen()
        hintBar.assertPinnedToBottom()
    }

    @Test
    fun operationRunningKeepsTheHintBarAtTheBottom() {
        hintBar.showRunningOperation()
        hintBar.assertPinnedToBottom()
    }

    @Test
    fun readOnlyAndSelfEvidentScreensHideTheHintBar() {
        hintBar.showLoadingDetails()
        hintBar.assertBarAbsent()
    }

    @Test
    fun detailsNotFoundHidesTheHintBar() {
        hintBar.showDetailsNotFound()
        hintBar.assertBarAbsent()
    }

    @Test
    fun storageLoadingHidesTheHintBar() {
        hintBar.showLoadingStorage()
        hintBar.assertBarAbsent()
    }

    @Test
    fun actionsEmptyHidesTheHintBar() {
        hintBar.showEmptyActions()
        hintBar.assertBarAbsent()
    }
}
