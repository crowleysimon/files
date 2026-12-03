package com.crowleysimon.files.benchmark

import android.view.KeyEvent
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun dpadScrollRecents() = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.COLD,
        setupBlock = { pressHome() },
    ) {
        startActivityAndWait()
        device.waitForIdle()
        repeat(15) { device.pressKeyCode(KeyEvent.KEYCODE_DPAD_DOWN) }
        repeat(15) { device.pressKeyCode(KeyEvent.KEYCODE_DPAD_UP) }
    }

    private companion object {
        const val PACKAGE_NAME = "com.crowleysimon.files"
    }
}
