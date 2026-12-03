package com.crowleysimon.files.ui.components

import androidx.compose.ui.input.key.Key
import com.crowleysimon.family.ui.input.isActionKey
import com.crowleysimon.family.ui.input.isInitialPress
import com.crowleysimon.family.ui.input.literalDigit
import com.crowleysimon.family.ui.input.numberShortcut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyRepeatTest {
    @Test
    fun onlyTheInitialPressIsAnAction() {
        assertTrue(isInitialPress(0))
        assertFalse(isInitialPress(1))
        assertFalse(isInitialPress(7))
    }

    @Test
    fun numberKeysMapToShortcuts() {
        assertEquals(1, Key.One.numberShortcut())
        assertEquals(9, Key.Nine.numberShortcut())
        assertEquals(null, Key.Zero.numberShortcut())
    }

    @Test
    fun zeroIsStillALiteralDigitForTextFields() {
        assertEquals('0', Key.Zero.literalDigit())
        assertEquals('9', Key.Nine.literalDigit())
        assertEquals(null, Key.A.literalDigit())
    }

    @Test
    fun actionKeysAreGuardedAndDirectionsAreNot() {
        assertTrue(isActionKey(Key.DirectionCenter))
        assertTrue(isActionKey(Key.Call))
        assertTrue(isActionKey(Key.One))
        assertFalse(isActionKey(Key.DirectionUp))
        assertFalse(isActionKey(Key.DirectionLeft))
    }
}
