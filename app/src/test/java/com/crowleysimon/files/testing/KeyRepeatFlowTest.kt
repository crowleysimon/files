package com.crowleysimon.files.testing

import androidx.compose.ui.input.key.Key
import com.crowleysimon.family.ui.input.isActionKey
import com.crowleysimon.family.ui.input.isInitialPress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyRepeatFlowTest {
    @Test
    fun actionKeysOnlyFireOnTheInitialPress() {
        assertTrue(isInitialPress(0))
        assertFalse(isInitialPress(1))
        assertFalse(isInitialPress(20))
    }

    @Test
    fun callAndNumberKeysAreActionsButDirectionsAreNot() {
        assertTrue(isActionKey(Key.Call))
        assertTrue(isActionKey(Key.Enter))
        assertTrue(isActionKey(Key.DirectionCenter))
        assertTrue(isActionKey(Key.One))
        assertTrue(isActionKey(Key.Nine))
        assertFalse(isActionKey(Key.DirectionUp))
        assertFalse(isActionKey(Key.DirectionDown))
    }
}
