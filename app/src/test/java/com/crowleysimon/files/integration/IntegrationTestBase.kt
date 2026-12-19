package com.crowleysimon.files.integration

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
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

    /**
     * Sends a key down the path the platform uses before the IME: ViewRootImpl
     * hands it to the focused view, which gives Compose's
     * `onPreInterceptKeyBeforeSoftKeyboard` nodes first refusal. A key consumed
     * here never reaches Traditional T9's printable-key filter.
     */
    protected fun dispatchBeforeIme(keyCode: Int, action: Int = KeyEvent.ACTION_DOWN): Boolean {
        composeRule.runOnUiThread {
            composeView().requestFocus()
        }
        composeRule.waitForIdle()
        var consumed = false
        composeRule.runOnUiThread {
            consumed = composeView().dispatchKeyEventPreIme(KeyEvent(action, keyCode))
        }
        composeRule.waitForIdle()
        return consumed
    }

    protected fun editableText(tag: String): String =
        composeRule.onNodeWithTag(tag)
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text

    private fun composeView() =
        (composeRule.onRoot().fetchSemanticsNode().root as ViewRootForTest).view

    protected fun back() {
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
    }

    protected fun registerViewHandler() {
        val component = ComponentName("com.example.viewer", "com.example.viewer.ViewActivity")
        val pm = shadowOf(composeRule.activity.packageManager)
        pm.addActivityIfNotPresent(component)
        val filter = IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addDataScheme("content")
            addDataType("*/*")
        }
        pm.addIntentFilterForActivity(component, filter)
    }

    protected fun nextStartedIntent() = shadowOf(composeRule.activity).nextStartedActivity
}
