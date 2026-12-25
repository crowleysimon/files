package com.crowleysimon.files.integration

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import com.crowleysimon.files.MainActivity
import com.crowleysimon.files.data.FilesDatabase
import com.crowleysimon.files.data.RecentOpenDao
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.integration.FilesHomeRobot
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

/** Real Hilt activity and storage; the robot owns only UI and platform mechanics. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [34], qualifiers = "w320dp-h480dp")
abstract class IntegrationTestBase {
    protected val fixture = IntegrationFixture()

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val app = FilesActivityRobot()

    protected val home = FilesHomeRobot(app)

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

    protected fun waitForText(text: String) = app.awaitText(text)

    protected fun waitForGoneText(text: String) = app.awaitTextGone(text)

    protected fun waitForTag(tag: String) = app.awaitTag(tag)

    protected fun focusHome() = home.focusFiles()

    protected fun pressHome(key: Key) = home.pressGridKey(key)

    protected fun dispatchHardware(keyCode: Int, repeat: Int = 0) = app.dispatchHardware(keyCode, repeat)

    /** Preserve the actual pre-IME ViewRoot dispatch required by these flows. */
    protected fun dispatchBeforeIme(keyCode: Int, action: Int = KeyEvent.ACTION_DOWN): Boolean =
        app.dispatchBeforeIme(keyCode, action)

    protected fun editableText(tag: String): String = app.editableText(tag)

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
