package com.crowleysimon.files.testing.robots.flows

import com.crowleysimon.files.testing.robots.FilesActivityRobot
import com.crowleysimon.files.testing.robots.ScreenRobot
import org.junit.Assert.assertEquals

/** Layout assertions for the activity-wide hint bar. */
class FilesHintBarFlowRobot(app: FilesActivityRobot) : ScreenRobot<FilesActivityRobot>(app) {
    fun assertPinnedToBottom() {
        val root = rootBounds()
        val bar = tagBounds(HINT_BAR)
        assertEquals(root.bottom.value, bar.bottom.value, 1f)
    }

    fun assertHidden() = assertTagAbsent(HINT_BAR)

    private companion object {
        const val HINT_BAR = "hint-bar"
    }
}
