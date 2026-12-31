package com.crowleysimon.files.testing.robots.pickers

import android.content.Intent

/** One-shot GET_CONTENT picker: each accepted document is delivered immediately. */
class SinglePickerRobot : PickerActivityRobot(
    Intent(Intent.ACTION_GET_CONTENT).setType("text/plain"),
) {
    fun awaitFile(name: String) = awaitText(name)

    fun awaitSelectAction() = awaitText("Select")

    fun assertFileSelected(name: String) = assertTextSelected(name)

    fun deliverFocusedFileWithCallHint() {
        observeResultActivity()
        clickTag("hint-Call")
        awaitResultDelivery()
    }

    fun deliverFileByClick(name: String) {
        observeResultActivity()
        clickText(name)
        awaitResultDelivery()
    }

    fun openDetailsWithStarHint() = clickStarHint()

    fun awaitDetails() = awaitText("Details")

    fun awaitModifiedDetails() = awaitText("Modified")

    fun assertDetailsExist() = assertTextExists("Details")

    fun assertActionsTitleAbsent() = assertTextAbsent("Actions")

    fun assertActionsListAbsent() = assertTagAbsent("actions-list")

    fun assertFileExists(name: String) = assertTextExists(name)

    fun search(query: String) = searchForText(query)

    fun assertSearchClosed() = assertTagAbsent("search-field")

    fun cancelWithBack() {
        assertTagAbsent("hint-Back")
        dispatchBack()
    }
}
