package com.crowleysimon.files.integration

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.view.KeyEvent
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf

@HiltAndroidTest
class MainActivityEdgeAndRepeatFlowTest : IntegrationTestBase() {
    @Test
    fun renameValidationErrorsBlockSaveUntilCorrected() {
        home.awaitEntry("one.txt")
        home.openFolderFromRecent("Documents", position = 2, expectedEntry = "note.md")

        // Focus note.md (item 2) -> * -> Rename (3).
        home.focusAt(2, "note.md")
        app.actions.openWithStar()
        app.actions.choose(3)
        app.editName.awaitField()

        // Unchanged name is rejected.
        app.editName.submit()
        app.editName.awaitValidationError("That is already the name.")

        // Path separator is rejected.
        app.editName.replaceName("bad/name.md")
        app.editName.submit()
        app.editName.awaitValidationError("A name cannot contain / or \\")

        // Existing sibling name is rejected by real filesystem check.
        app.editName.replaceName("report.txt")
        app.editName.submit()
        app.editName.awaitValidationError("A file or folder with that name already exists")
        assertTrue(fixture.note.isFile)
        assertTrue(fixture.report.isFile)

        // Valid name succeeds and persists to disk.
        app.editName.replaceName("fixed.md")
        app.editName.submit()
        home.awaitEntry("fixed.md")
        assertFalse(fixture.note.exists())
        assertTrue(fixture.file("Documents/fixed.md").isFile)
    }

    @Test
    fun shareActionLaunchesSendChooserWithFileProviderUri() {
        registerSendHandler()
        home.awaitEntry("one.txt")
        home.focus()

        // Recent tab focuses one.txt -> * -> Share (2).
        app.actions.openWithStar()
        app.actions.choose(2)

        app.awaitActivityStarted()

        val chooser = nextStartedIntent()
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        val sendIntent = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(sendIntent)
        assertEquals(Intent.ACTION_SEND, sendIntent!!.action)
        val streamUri = sendIntent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        assertNotNull(streamUri)
        assertEquals("content", streamUri!!.scheme)
        assertEquals("${activity.packageName}.fileprovider", streamUri.authority)
        assertTrue((sendIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

        // Actions popped back to Home after launching share.
        home.awaitEntry("one.txt")
        app.actions.assertClosed()
    }

    @Test
    fun heldHardwareKeyStreamsCollapseToSingleAction() {
        registerViewHandler()
        home.awaitEntry("one.txt")
        home.focus()

        // Held * stream: DOWN(0), DOWN(1), DOWN(2), DOWN(3), UP(3) pushes Actions only once.
        app.holdKey(KeyEvent.KEYCODE_STAR, repeats = 3)
        app.actions.awaitOpen()
        app.back()
        home.awaitEntry("one.txt")
        app.actions.assertClosed()

        // Held # stream pushes Search only once.
        home.focus()
        app.holdKey(KeyEvent.KEYCODE_POUND, repeats = 3)
        app.search.awaitField()
        app.back()
        home.awaitEntry("one.txt")
        app.search.assertFieldAbsent()

        // Held Call stream starts at most one chooser.
        home.focus()
        app.holdKey(KeyEvent.KEYCODE_CALL, repeats = 3)
        app.awaitActivityStarted()
        assertEquals(Intent.ACTION_CHOOSER, nextStartedIntent()?.action)
        assertNull(shadowOf(activity).peekNextStartedActivity())
    }

    private fun registerSendHandler() {
        val component = ComponentName("com.example.sharer", "com.example.sharer.ShareActivity")
        val pm = shadowOf(activity.packageManager)
        pm.addActivityIfNotPresent(component)
        val filter = IntentFilter(Intent.ACTION_SEND).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addDataType("*/*")
        }
        pm.addIntentFilterForActivity(component, filter)
    }
}
