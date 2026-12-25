package com.crowleysimon.files.testing.robots.flows

import android.os.SystemClock
import android.view.KeyEvent
import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot
import org.robolectric.Shadows.shadowOf

/** Native activity key dispatch, including the original held-key event timing. */
class FilesHardwareFlowRobot(app: FilesActivityRobot) : ScreenRobot<FilesActivityRobot>(app) {
    fun pressCall(repeat: Int = 0) = driver.dispatchHardware(KeyEvent.KEYCODE_CALL, repeat)

    fun holdStar(repeats: Int) = holdHardwareKey(KeyEvent.KEYCODE_STAR, repeats)

    fun holdPound(repeats: Int) = holdHardwareKey(KeyEvent.KEYCODE_POUND, repeats)

    fun holdCall(repeats: Int) = holdHardwareKey(KeyEvent.KEYCODE_CALL, repeats)

    fun awaitActivityStarted() {
        waitUntil(5_000) {
            shadowOf(driver.activity).peekNextStartedActivity() != null
        }
    }

    /**
     * Dispatches DOWN(0), DOWN(1), ..., DOWN(repeats), UP(repeats), one event per
     * frame with no UP between repeats, retaining the original event timestamps.
     */
    private fun holdHardwareKey(keyCode: Int, repeats: Int) {
        val downTime = SystemClock.uptimeMillis()
        for (repeat in 0..repeats) {
            runOnUiThread {
                val now = downTime + repeat * 50L
                driver.activity.dispatchKeyEvent(
                    KeyEvent(downTime, now, KeyEvent.ACTION_DOWN, keyCode, repeat),
                )
            }
            waitForIdle()
        }
        runOnUiThread {
            val now = downTime + (repeats + 1) * 50L
            driver.activity.dispatchKeyEvent(
                KeyEvent(downTime, now, KeyEvent.ACTION_UP, keyCode, repeats),
            )
        }
        waitForIdle()
    }
}
