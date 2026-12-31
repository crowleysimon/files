package com.crowleysimon.files.integration

import android.app.Activity
import android.provider.DocumentsContract
import com.crowleysimon.files.provider.DocumentIds
import com.crowleysimon.files.testing.robots.pickers.MultiPickerRobot
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(
    application = HiltTestApplication::class,
    sdk = [34],
    qualifiers = "w320dp-h480dp",
)
class MainActivityMultiPickerFlowTest {
    private val fixture = IntegrationFixture()

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val picker = MultiPickerRobot()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun callAndOkCollectTwoDocuments() {
        picker.awaitFile("one.txt")
        picker.focusFiles()

        picker.startSelectionWithCallHint()
        picker.selectNextFile()
        picker.deliverSelectionWithCallHint()

        assertEquals(Activity.RESULT_OK, picker.activityResultCode)
        val clip = picker.activityResultIntent?.clipData
        assertNotNull(clip)
        assertEquals(2, clip!!.itemCount)
        val paths = (0 until clip.itemCount).map { index ->
            DocumentIds.decode(DocumentsContract.getDocumentId(clip.getItemAt(index).uri))
        }.toSet()
        assertEquals(setOf(fixture.one.absolutePath, fixture.note.absolutePath), paths)
    }

    @Test
    fun searchStarHintOpensActionsInMultiPickerMode() {
        picker.awaitFile("one.txt")
        picker.search("note")

        picker.awaitFile("note.md")
        picker.assertSearchShowsActions()
        picker.openActionsWithStarHint()
    }

    @Test
    fun backCancelsTheMultiPicker() {
        picker.awaitFile("one.txt")

        picker.cancelWithBack()

        assertEquals(Activity.RESULT_CANCELED, picker.activityResultCode)
        assertTrue(picker.activityIsFinishing)
    }
}
