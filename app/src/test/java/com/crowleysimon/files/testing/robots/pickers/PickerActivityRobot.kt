package com.crowleysimon.files.testing.robots.pickers

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.crowleysimon.files.MainActivity
import com.crowleysimon.files.testing.robots.ComposeRobot
import org.robolectric.Shadows.shadowOf

/** Owns the original intent-driven ActivityScenarioRule and AndroidComposeTestRule factory. */
abstract class PickerActivityRobot(intent: Intent) : ComposeRobot<
    androidx.compose.ui.test.junit4.AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
>(
    AndroidComposeTestRule(ActivityScenarioRule<MainActivity>(intent)) { rule ->
        lateinit var activity: MainActivity
        rule.scenario.onActivity { activity = it }
        activity
    },
) {
    private var resultActivity: MainActivity? = null

    val activityResultCode: Int
        get() = shadowOf(requireResultActivity()).resultCode

    val activityResultIntent: Intent?
        get() = shadowOf(requireResultActivity()).resultIntent

    val activityPackageName: String
        get() = requireResultActivity().packageName

    val activityIsFinishing: Boolean
        get() = requireResultActivity().isFinishing

    protected fun observeResultActivity(): MainActivity = composeRule.activity.also { resultActivity = it }

    /** Do not add an idle wait here: delivery explicitly pumps the main looper below. */
    protected fun dispatchBack() {
        val owner = observeResultActivity()
        runOnUiThread { owner.onBackPressedDispatcher.onBackPressed() }
        awaitFinished(owner)
    }

    protected fun awaitResultDelivery() = awaitFinished(requireResultActivity())

    protected fun searchForText(query: String) {
        clickTag("hint-#")
        awaitTag("search-field")
        typeText("search-field", query)
        clickTag("hint-▼")
    }

    protected fun clickStarHint() = clickTag("hint-✱")

    /** A picker delivery hops through a ViewModel coroutine and needs the main looper drained. */
    private fun awaitFinished(owner: MainActivity) {
        waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            owner.isFinishing
        }
    }

    private fun requireResultActivity(): MainActivity =
        requireNotNull(resultActivity) { "No picker result has been requested" }
}
