package com.crowleysimon.files.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigatorTest {
    @Test
    fun pushPopReplaceAndPopToRootKeepTheInvariant() {
        val navigator = Navigator()
        assertEquals(Screen.Home, navigator.current)
        navigator.push(Screen.Settings)
        navigator.push(Screen.Storage)
        assertEquals(Screen.Storage, navigator.current)
        navigator.replaceTop(Screen.Details("/a/b.txt"))
        assertEquals(Screen.Details("/a/b.txt"), navigator.current)
        assertTrue(navigator.pop())
        assertEquals(Screen.Settings, navigator.current)
        navigator.push(Screen.Search("/a"))
        navigator.popToRoot()
        assertEquals(Screen.Home, navigator.current)
    }

    @Test
    fun removedRoutesAreReportedSoTheirSaveableStateCanBeEvicted() {
        val removed = mutableListOf<Screen>()
        val navigator = Navigator()
        navigator.onScreenRemoved = { removed += it }

        navigator.push(Screen.Search(null))
        navigator.push(Screen.Details("/a"))
        navigator.replaceTop(Screen.Settings)
        navigator.push(Screen.Storage)
        navigator.pop()
        navigator.push(Screen.Actions(null, false, false, listOf("/a"), false))
        navigator.push(Screen.Details("/b"))
        navigator.popToRoot()

        assertEquals(
            listOf(
                Screen.Details("/a"),
                Screen.Storage,
                Screen.Details("/b"),
                Screen.Actions(null, false, false, listOf("/a"), false),
                Screen.Settings,
                Screen.Search(null),
            ),
            removed,
        )
    }

    @Test
    fun containsReportsRoutesStillInTheStack() {
        val navigator = Navigator()
        navigator.push(Screen.Search(null))
        navigator.push(Screen.Details("content://media/1"))

        assertTrue(navigator.contains(Screen.Search(null)))
        assertTrue(navigator.contains(Screen.Details("content://media/1")))
        assertFalse(navigator.contains(Screen.Settings))

        navigator.pop()
        assertFalse(navigator.contains(Screen.Details("content://media/1")))
        assertTrue(navigator.contains(Screen.Search(null)))
    }

    @Test
    fun everyScreenSaveKeyRoundTrips() {
        val screens = listOf(
            Screen.Home,
            Screen.Search(null),
            Screen.Search("/storage/emulated/0/Download"),
            Screen.Actions(null, false, false, emptyList(), true, "selection"),
            Screen.Actions("/a", true, true, emptyList(), false),
            Screen.Details("/a/b c.txt"),
            Screen.EditName("/a", "b c.txt", false),
            Screen.EditName("/a", null, true),
            Screen.Destination(emptyList(), true, "/a", "selection"),
            Screen.Operation("operation-id"),
            Screen.ConfirmDelete(emptyList(), "selection"),
            Screen.Settings,
            Screen.Storage,
        )
        screens.forEach { screen ->
            assertEquals(screen, screenForKey(screen.saveKey()))
        }
    }

    @Test
    fun staleSavedKeysAreDropped() {
        assertNull(screenForKey("not-a-screen"))
        assertNull(screenForKey("details:"))
        assertNull(screenForKey("actions:too:few:parts"))
    }

    @Test
    fun keyOverridesAreOwnerKeyed() {
        val navigator = Navigator()
        val controller = AppController(navigator)
        var ownerA = 0
        var ownerB = 0
        val a = Any()
        val b = Any()
        controller.setKeyOverride(a) { ownerA++; true }
        controller.handleKey(HardwareKey.Call)
        controller.setKeyOverride(b) { ownerB++; true }
        controller.handleKey(HardwareKey.Call)
        controller.clearKeyOverride(a)
        controller.handleKey(HardwareKey.Call)
        assertEquals(1, ownerA)
        assertEquals(2, ownerB)
    }

    @Test
    fun disabledShortcutsDoNothing() {
        val controller = AppController(Navigator())
        var fired = 0
        controller.setKeyOverride(Any()) { fired++; true }
        controller.hardwareShortcutsEnabled = false
        controller.handleKey(HardwareKey.Call)
        assertEquals(0, fired)
    }
}
