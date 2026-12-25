package com.crowleysimon.files.testing.robots.screens

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.crowleysimon.files.testing.robots.ComposeRobot
import com.crowleysimon.files.testing.robots.ScreenRobot
import com.crowleysimon.files.ui.screens.editname.EditNameScreen
import com.crowleysimon.files.ui.theme.FilesTheme

/** The original real ComponentActivity owner used by EditNameTest. */
class EditNameActivityHarness : ComposeRobot<
    AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>
    >(createAndroidComposeRule<ComponentActivity>()) {
    fun dispatchBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        waitForIdle()
    }

    // Robolectric cannot exercise the IME, so drive the same WindowInsets state Compose reads.
    fun dispatchImeVisibility(visible: Boolean) {
        val view = composeRule.onRoot().fetchSemanticsNode().root as ViewRootForTest
        val insets = WindowInsetsCompat.Builder()
            .setVisible(WindowInsetsCompat.Type.ime(), visible)
            .setInsets(
                WindowInsetsCompat.Type.ime(),
                if (visible) Insets.of(0, 0, 0, 300) else Insets.NONE,
            )
            .build()
        composeRule.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(view.view, insets)
        }
        waitForIdle()
    }
}

/** Rename editing, save actions, real activity Back, and real ViewRoot IME insets. */
class EditNameScreenRobot(
    private val activity: EditNameActivityHarness,
) : ScreenRobot<EditNameActivityHarness>(activity) {
    fun show(
        initialName: String,
        onSave: (String) -> Unit,
        onBack: (() -> Unit)? = null,
    ) {
        activity.setContent {
            FilesTheme {
                EditNameScreen(
                    initialName = initialName,
                    isDirectory = false,
                    saving = false,
                    nameError = null,
                    failure = null,
                    onSave = onSave,
                    onBack = onBack,
                )
            }
        }
    }

    fun enterLiteralTwo() = pressKey(Key.Two, NAME_FIELD)

    fun replaceName(text: String) = replaceText(NAME_FIELD, text)

    fun submitName() = submitText(NAME_FIELD)

    fun assertNameContains(text: String) = assertTagTextContains(NAME_FIELD, text)

    fun assertNameFieldFocused() = assertTagFocused(NAME_FIELD)

    fun assertSaveFocused() = assertTagFocused(SAVE_ACTION)

    fun assertHintDisplayed(text: String) = assertTextDisplayed(text)

    fun assertHintAbsent(text: String) = assertTextAbsent(text)

    fun assertInvalidPathSeparatorDisplayed() = assertTextDisplayed("A name cannot contain / or \\")

    fun clickBackHint() = clickTag("hint-Back")

    fun clickMoveToSaveHint() = clickTag("hint-▼")

    fun clickSaveHint() = clickTag("hint-OK")

    fun assertBackHintAbsent() = assertTagAbsent("hint-Back")

    fun setImeVisible(visible: Boolean) = activity.dispatchImeVisibility(visible)

    fun pressBack() = activity.dispatchBack()

    private companion object {
        const val NAME_FIELD = "edit-name-field"
        const val SAVE_ACTION = "edit-name-save"
    }
}
