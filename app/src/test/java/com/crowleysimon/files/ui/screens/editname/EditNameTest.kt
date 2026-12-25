package com.crowleysimon.files.ui.screens.editname

import com.crowleysimon.files.testing.robots.screens.EditNameActivityHarness
import com.crowleysimon.files.testing.robots.screens.EditNameScreenRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EditNameTest {
    @get:Rule
    val screen = EditNameActivityHarness()

    private val editName = EditNameScreenRobot(screen)

    @Test
    fun hardwareDigitsAreLiteralCharacters() {
        editName.show(initialName = "note", onSave = {})

        editName.enterLiteralTwo()
        editName.assertNameContains("2")
    }

    @Test
    fun prefilledNameSavesExplicitlyAndInvalidNamesDoNot() {
        var saved: String? = null
        editName.show(initialName = "old.txt", onSave = { saved = it })

        editName.assertNameContains("old.txt")
        editName.replaceName("/")
        editName.submitName()
        screen.runOnIdle { assertNull(saved) }
        editName.assertInvalidPathSeparatorDisplayed()

        editName.replaceName("new.txt")
        editName.submitName()
        screen.runOnIdle { assertEquals("new.txt", saved) }
    }

    @Test
    fun fieldHintsEraseTextMoveFocusToSaveAndOkSaves() {
        var saved: String? = null
        editName.show(
            initialName = "note",
            onSave = { saved = it },
            onBack = {},
        )

        editName.assertHintDisplayed("Erase")
        editName.replaceName("note")
        editName.clickBackHint()
        editName.assertNameContains("not")

        editName.clickMoveToSaveHint()
        editName.assertSaveFocused()
        editName.assertBackHintAbsent()

        editName.clickSaveHint()
        screen.runOnIdle { assertEquals("not", saved) }
    }

    @Test
    fun hardwareBackErasesWhileTextRemainsThenCloses() {
        var backed = 0
        editName.show(
            initialName = "note",
            onSave = {},
            onBack = { backed++ },
        )

        editName.assertNameFieldFocused()
        editName.replaceName("note")
        editName.setImeVisible(false)
        editName.assertHintDisplayed("Erase")

        editName.pressBack()
        editName.assertNameContains("not")
        editName.pressBack()
        editName.assertNameContains("no")
        editName.pressBack()
        editName.assertNameContains("n")
        editName.pressBack()

        editName.assertHintDisplayed("Close")
        editName.pressBack()
        screen.runOnIdle { assertEquals(1, backed) }
    }

    @Test
    fun backHintNamesEraseWhileTextRemainsEvenWithTheImeUp() {
        var backed = 0
        editName.show(
            initialName = "note",
            onSave = {},
            onBack = { backed++ },
        )

        // TT9 on the F25 maps Back to its backspace key, so hardware Back
        // erases while text remains instead of hiding the IME. The hint must
        // name that, and tapping it is the fallback for the swallowed press.
        editName.setImeVisible(true)
        editName.replaceName("note")
        editName.assertHintDisplayed("Erase")
        editName.assertHintAbsent("Close")
        editName.clickBackHint()
        editName.assertNameContains("not")

        editName.replaceName("")
        editName.assertHintDisplayed("Close")
        editName.assertHintAbsent("Erase")
        editName.clickBackHint()
        screen.runOnIdle { assertEquals(1, backed) }
    }
}
