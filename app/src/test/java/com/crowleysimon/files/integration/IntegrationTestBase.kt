package com.crowleysimon.files.integration

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.crowleysimon.files.MainActivity
import com.crowleysimon.files.data.FilesDatabase
import com.crowleysimon.files.data.RecentOpenDao
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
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
abstract class IntegrationTestBase {
    protected val fixture = IntegrationFixture()

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var database: FilesDatabase

    @Inject
    lateinit var recentOpens: RecentOpenDao

    @Before
    fun integrationSetUp() {
        hiltRule.inject()
        resetFileProviderCache()
        runBlocking { recentOpens.clear() }
        composeRule.waitForIdle()
    }

    private fun resetFileProviderCache() {
        // Robolectric gives every test method a new external-storage root, but
        // FileProvider caches its parsed PathStrategy statically by authority.
        runCatching {
            val field = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (field.get(null) as MutableMap<String, *>).clear()
        }
    }

    protected fun waitForText(text: String) {
        composeRule.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 5_000)
    }

    protected fun waitForGoneText(text: String) {
        composeRule.waitUntilDoesNotExist(hasText(text), timeoutMillis = 5_000)
    }

    protected fun waitForTag(tag: String) {
        composeRule.waitUntilExactlyOneExists(hasTestTag(tag), timeoutMillis = 5_000)
    }

    protected fun focusHome() {
        composeRule.onNodeWithTag("home-list").requestFocus()
        composeRule.waitForIdle()
    }

    protected fun pressHome(key: Key) {
        composeRule.onNodeWithTag("home-list").performKeyInput { pressKey(key) }
    }

    protected fun dispatchHardware(keyCode: Int, repeat: Int = 0) {
        composeRule.runOnUiThread {
            val now = android.os.SystemClock.uptimeMillis()
            composeRule.activity.dispatchKeyEvent(
                KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, repeat),
            )
            composeRule.activity.dispatchKeyEvent(
                KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, repeat),
            )
        }
        composeRule.waitForIdle()
    }

    protected fun back() {
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
    }

    protected fun nextStartedIntent() = shadowOf(composeRule.activity).nextStartedActivity
}
