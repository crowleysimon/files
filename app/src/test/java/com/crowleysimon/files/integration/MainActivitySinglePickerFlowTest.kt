package com.crowleysimon.files.integration

import android.app.Activity
import android.content.Intent
import android.provider.DocumentsContract
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.crowleysimon.files.MainActivity
import com.crowleysimon.files.provider.DocumentIds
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
import org.robolectric.Shadows.shadowOf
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
    private val pickerIntent = Intent(Intent.ACTION_GET_CONTENT).setType("text/plain")

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    private val scenarioRule = ActivityScenarioRule<MainActivity>(pickerIntent)

    @get:Rule(order = 1)
    val composeRule = AndroidComposeTestRule(scenarioRule) { rule ->
        lateinit var activity: MainActivity
        rule.scenario.onActivity { activity = it }
        activity
    }

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun callHintDeliversOneReadOnlyDocumentUri() {
        waitForText("one.txt")
        waitForText("Select")
        val activity = composeRule.activity

        composeRule.onNodeWithTag("hint-Call").performClick()
        awaitFinished(activity)

        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        val result = shadowOf(activity).resultIntent
        assertNotNull(result)
        val uri = result!!.data
        assertNotNull(uri)
        assertEquals("content", uri!!.scheme)
        assertEquals("${activity.packageName}.documents", uri.authority)
        assertEquals(fixture.one.absolutePath, DocumentIds.decode(DocumentsContract.getDocumentId(uri)))
    }

    @Test
    fun clickingARowAlsoDeliversTheDocument() {
        waitForText("one.txt")
        val activity = composeRule.activity

        composeRule.onNodeWithText("one.txt").performClick()
        awaitFinished(activity)

        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        val uri = shadowOf(activity).resultIntent?.data
        assertNotNull(uri)
        assertEquals(fixture.one.absolutePath, DocumentIds.decode(DocumentsContract.getDocumentId(uri!!)))
    }

    @Test
    fun starHintOpensDetailsInsteadOfActions() {
        waitForText("one.txt")
        composeRule.onNodeWithText("one.txt").assertIsSelected()
        composeRule.onNodeWithTag("hint-✱").performClick()

        waitForText("Details")
        composeRule.onNodeWithTag("actions-list").assertDoesNotExist()
        composeRule.onNodeWithText("one.txt").assertExists()
    }

    @Test
    fun searchStarHintOpensDetailsInSinglePickerMode() {
        waitForText("one.txt")
        composeRule.onNodeWithTag("hint-#").performClick()
        composeRule.waitUntilExactlyOneExists(
            androidx.compose.ui.test.hasTestTag("search-field"),
            timeoutMillis = 5_000,
        )

        composeRule.onNodeWithTag("search-field").performTextInput("one")
        composeRule.onNodeWithTag("hint-▼").performClick()
        waitForText("one.txt")
        composeRule.onNodeWithText("Details").assertExists()
        composeRule.onNodeWithText("Actions").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-✱").performClick()
        waitForText("Modified")
        composeRule.onNodeWithTag("search-field").assertDoesNotExist()
        composeRule.onNodeWithTag("actions-list").assertDoesNotExist()
    }

    @Test
    fun backCancelsThePicker() {
        waitForText("one.txt")
        val activity = composeRule.activity

        composeRule.onNodeWithTag("hint-Back").assertDoesNotExist()
        composeRule.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        awaitFinished(activity)

        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
        assertTrue(activity.isFinishing)
    }

    private fun waitForText(text: String) {
        composeRule.waitUntilExactlyOneExists(
            androidx.compose.ui.test.hasText(text),
            timeoutMillis = 5_000,
        )
    }

    /**
     * A picker delivery hops through a ViewModel coroutine. The manual
     * ActivityScenario rule does not drain the Robolectric main looper for us,
     * so do that while waiting for the Activity to finish.
     */
    private fun awaitFinished(activity: MainActivity) {
        composeRule.waitUntil(5_000) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            activity.isFinishing
        }
    }
}
