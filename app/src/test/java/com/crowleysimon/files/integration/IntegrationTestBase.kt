package com.crowleysimon.files.integration

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.crowleysimon.files.MainActivity
import com.crowleysimon.files.data.FilesDatabase
import com.crowleysimon.files.data.RecentOpenDao
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.FilesHomeRobot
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

/** Real Hilt activity and storage; [app] owns the MainActivity and screen robots. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [34], qualifiers = "w320dp-h480dp")
abstract class IntegrationTestBase {
    protected val fixture = IntegrationFixture()

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val app = FilesActivityRobot()

    protected val composeRule get() = app.composeRule

    protected val home: FilesHomeRobot get() = app.home

    protected val activity: MainActivity get() = app.activity

    @Inject
    lateinit var database: FilesDatabase

    @Inject
    lateinit var recentOpens: RecentOpenDao

    @Before
    fun integrationSetUp() {
        hiltRule.inject()
        resetFileProviderCache()
        runBlocking { recentOpens.clear() }
        app.waitForIdle()
    }

    private fun resetFileProviderCache() {
        // FileProvider's static PathStrategy cache must be cleared for each root.
        runCatching {
            val field = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (field.get(null) as MutableMap<String, *>).clear()
        }
    }

    // Minimal helpers retained for the reverted origin/main Insets and KeyRepeat flow tests.
    protected fun waitForText(text: String) {
        composeRule.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 5_000)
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

    protected fun dispatchHardware(keyCode: Int, repeat: Int = 0) =
        app.dispatchHardware(keyCode, repeat)

    protected fun back() = app.back()

    protected fun registerViewHandler() {
        val component = ComponentName("com.example.viewer", "com.example.viewer.ViewActivity")
        val pm = shadowOf(activity.packageManager)
        pm.addActivityIfNotPresent(component)
        val filter = IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addDataScheme("content")
            addDataType("*/*")
        }
        pm.addIntentFilterForActivity(component, filter)
    }

    protected fun nextStartedIntent() = shadowOf(activity).nextStartedActivity
}
