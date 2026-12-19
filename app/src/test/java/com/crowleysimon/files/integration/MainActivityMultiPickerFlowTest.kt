package com.crowleysimon.files.integration

import android.app.Activity
import android.content.Intent
import android.provider.DocumentsContract
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.junit4.v2.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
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
class MainActivityMultiPickerFlowTest {
    private val fixture = IntegrationFixture()
    private val pickerIntent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .setType("text/*")
        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)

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
    fun callAndOkCollectTwoDocuments() {
        waitForText("one.txt")
        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.waitForIdle()
        val activity = composeRule.activity

        composeRule.onNodeWithTag("hint-Call").performClick()
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onNodeWithTag("hint-Call").performClick()
        awaitFinished(activity)

        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        val clip = shadowOf(activity).resultIntent?.clipData
        assertNotNull(clip)
        assertEquals(2, clip!!.itemCount)
        val paths = (0 until clip.itemCount).map { index ->
            DocumentIds.decode(DocumentsContract.getDocumentId(clip.getItemAt(index).uri))
        }.toSet()
        assertEquals(setOf(fixture.one.absolutePath, fixture.note.absolutePath), paths)
    }

    @Test
    fun searchStarHintOpensActionsInMultiPickerMode() {
        waitForText("one.txt")
        composeRule.onNodeWithTag("hint-#").performClick()
        composeRule.waitUntilExactlyOneExists(
            androidx.compose.ui.test.hasTestTag("search-field"),
            timeoutMillis = 5_000,
        )

        composeRule.onNodeWithTag("search-field").performTextInput("note")
        composeRule.onNodeWithTag("hint-▼").performClick()
        waitForText("note.md")
        composeRule.onNodeWithText("Actions").assertExists()
        composeRule.onNodeWithText("Details").assertDoesNotExist()
        composeRule.onNodeWithTag("hint-✱").performClick()
        composeRule.waitUntilExactlyOneExists(
            androidx.compose.ui.test.hasTestTag("actions-list"),
            timeoutMillis = 5_000,
        )
    }

    @Test
    fun backCancelsTheMultiPicker() {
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

    private fun awaitFinished(activity: MainActivity) {
        composeRule.waitUntil(5_000) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            activity.isFinishing
        }
    }
}
