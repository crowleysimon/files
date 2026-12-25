package com.crowleysimon.files.integration

import android.app.Activity
import android.provider.DocumentsContract
import com.crowleysimon.files.provider.DocumentIds
import com.crowleysimon.files.testing.robots.pickers.SinglePickerRobot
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
class MainActivitySinglePickerFlowTest {
    private val fixture = IntegrationFixture()

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val picker = SinglePickerRobot()

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun callHintDeliversOneReadOnlyDocumentUri() {
        picker.awaitFile("one.txt")
        picker.awaitSelectAction()

        picker.deliverFocusedFileWithCallHint()

        assertEquals(Activity.RESULT_OK, picker.activityResultCode)
        val result = picker.activityResultIntent
        assertNotNull(result)
        val uri = result!!.data
        assertNotNull(uri)
        assertEquals("content", uri!!.scheme)
        assertEquals("${picker.activityPackageName}.documents", uri.authority)
        assertEquals(fixture.one.absolutePath, DocumentIds.decode(DocumentsContract.getDocumentId(uri)))
    }

    @Test
    fun clickingARowAlsoDeliversTheDocument() {
        picker.awaitFile("one.txt")

        picker.deliverFileByClick("one.txt")

        assertEquals(Activity.RESULT_OK, picker.activityResultCode)
        val uri = picker.activityResultIntent?.data
        assertNotNull(uri)
        assertEquals(fixture.one.absolutePath, DocumentIds.decode(DocumentsContract.getDocumentId(uri!!)))
    }

    @Test
    fun starHintOpensDetailsInsteadOfActions() {
        picker.awaitFile("one.txt")
        picker.assertFileSelected("one.txt")
        picker.openDetailsWithStarHint()

        picker.awaitDetails()
        picker.assertActionsListAbsent()
        picker.assertFileExists("one.txt")
    }

    @Test
    fun searchStarHintOpensDetailsInSinglePickerMode() {
        picker.awaitFile("one.txt")
        picker.search("one")

        picker.awaitFile("one.txt")
        picker.assertDetailsExist()
        picker.assertActionsTitleAbsent()
        picker.openDetailsWithStarHint()
        picker.awaitModifiedDetails()
        picker.assertSearchClosed()
        picker.assertActionsListAbsent()
    }

    @Test
    fun backCancelsThePicker() {
        picker.awaitFile("one.txt")

        picker.cancelWithBack()

        assertEquals(Activity.RESULT_CANCELED, picker.activityResultCode)
        assertTrue(picker.activityIsFinishing)
    }
}
