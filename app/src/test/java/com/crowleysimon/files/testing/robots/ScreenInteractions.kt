package com.crowleysimon.files.testing.robots

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.DpRect

/** Compose mechanics used by Files screens, not application-specific behavior. */
interface ScreenInteractions {
    fun waitForIdle()
    fun waitUntil(timeoutMillis: Long, condition: () -> Boolean)
    fun <T> runOnIdle(action: () -> T): T
    fun <T> runOnUiThread(action: () -> T): T
    fun awaitText(text: String)
    fun awaitTextGone(text: String)
    fun awaitTag(tag: String)
    fun assertTagDisplayed(tag: String)
    fun assertTagExists(tag: String)
    fun assertTagAbsent(tag: String)
    fun assertTagFocused(tag: String)
    fun assertTagNotFocused(tag: String)
    fun assertTagNotFocusable(tag: String)
    fun assertTagHasClickAction(tag: String)
    fun assertTextDisplayed(text: String, substring: Boolean = false)
    fun assertTextExists(text: String, substring: Boolean = false)
    fun assertTextAbsent(text: String, substring: Boolean = false)
    fun assertTagTextContains(tag: String, text: String, substring: Boolean = false)
    fun assertTagSelected(tag: String)
    fun assertTextSelected(text: String)
    fun clickTag(tag: String)
    fun clickText(text: String, substring: Boolean = false)
    fun focusTag(tag: String)
    fun pressKey(key: Key, tag: String)
    fun replaceText(tag: String, text: String)
    fun typeText(tag: String, text: String)
    fun submitText(tag: String)
    fun rootBounds(): DpRect
    fun tagBounds(tag: String): DpRect
    fun boundsInRoot(tag: String, displayed: Boolean = false): Rect
    fun boundsInRootOfText(text: String): Rect
    fun verticalScrollValue(tag: String): Float
    fun assertEnabledHintChips()
}
