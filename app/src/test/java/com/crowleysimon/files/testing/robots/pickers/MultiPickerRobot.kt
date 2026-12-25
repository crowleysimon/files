package com.crowleysimon.files.testing.robots.pickers

import android.content.Intent
import androidx.compose.ui.input.key.Key

/** Multi-select OPEN_DOCUMENT picker: selection is delivered as one ClipData result. */
class MultiPickerRobot : PickerActivityRobot(
    Intent(Intent.ACTION_OPEN_DOCUMENT)
        .setType("text/*")
        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true),
) {
    fun awaitFile(name: String) = awaitText(name)

    fun focusFiles() {
        focusTag(HOME_LIST)
        waitForIdle()
    }

    fun startSelectionWithCallHint() {
        observeResultActivity()
        clickTag("hint-Call")
    }

    fun selectNextFile() {
        pressKey(Key.DirectionDown, HOME_LIST)
        pressKey(Key.DirectionCenter, HOME_LIST)
    }

    fun deliverSelectionWithCallHint() {
        clickTag("hint-Call")
        awaitResultDelivery()
    }

    fun search(query: String) = searchForText(query)

    fun assertSearchShowsActions() {
        assertTextExists("Actions")
        assertTextAbsent("Details")
    }

    fun openActionsWithStarHint() {
        clickStarHint()
        awaitTag("actions-list")
    }

    fun cancelWithBack() {
        assertTagAbsent("hint-Back")
        dispatchBack()
    }

    private companion object {
        const val HOME_LIST = "home-list"
    }
}
