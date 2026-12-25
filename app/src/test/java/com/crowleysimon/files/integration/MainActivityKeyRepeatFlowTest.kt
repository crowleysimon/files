package com.crowleysimon.files.integration

import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.testing.robots.flows.FilesHardwareFlowRobot
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.robolectric.Shadows.shadowOf

@HiltAndroidTest
class MainActivityKeyRepeatFlowTest : IntegrationTestBase() {
    private val hardware = FilesHardwareFlowRobot(app)

    @Test
    fun repeatedDirectionPressesMoveMoreThanOneRow() {
        home.awaitFile("one.txt")
        home.focusFiles()

        home.pressGridKey(Key.DirectionDown)
        home.pressGridKey(Key.DirectionDown)

        home.assertFileSelected("photo.jpg")
    }

    @Test
    fun heldCallOpensAtMostOneChooser() {
        registerViewHandler()
        home.awaitFile("one.txt")
        home.focusFiles()

        hardware.pressCall(repeat = 0)
        hardware.awaitActivityStarted()
        assertEquals(
            android.content.Intent.ACTION_CHOOSER,
            shadowOf(activity).nextStartedActivity?.action,
        )

        hardware.pressCall(repeat = 1)
        assertNull(shadowOf(activity).peekNextStartedActivity())
    }
}
