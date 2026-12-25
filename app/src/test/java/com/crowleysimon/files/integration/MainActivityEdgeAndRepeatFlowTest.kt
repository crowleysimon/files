package com.crowleysimon.files.integration

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import com.crowleysimon.files.testing.robots.flows.FilesActionsFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesBrowseFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesEditNameFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesHardwareFlowRobot
import com.crowleysimon.files.testing.robots.flows.FilesSearchFlowRobot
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
    private val browse = FilesBrowseFlowRobot(app, home)
    private val search = FilesSearchFlowRobot(app, home)
    private val actions = FilesActionsFlowRobot(app)
    private val editName = FilesEditNameFlowRobot(app)
    private val hardware = FilesHardwareFlowRobot(app)

    @Test
    fun renameValidationErrorsBlockSaveUntilCorrected() {
        home.awaitFile("one.txt")
        browse.openDocuments()

        // Focus note.md (item 2) -> * -> Rename (3).
        browse.selectNoteForAction()
        actions.openWithStarAwaitingList()
        actions.focusList()
        actions.waitForIdle()
        actions.chooseRename()
        editName.awaitField()

        // Unchanged name is rejected.
        editName.submit()
        editName.awaitValidationError("That is already the name.")

        // Path separator is rejected.
        editName.replaceName("bad/name.md")
        editName.submit()
        editName.awaitValidationError("A name cannot contain / or \\")

        // Existing sibling name is rejected by real filesystem check.
        editName.replaceName("report.txt")
        editName.submit()
        editName.awaitValidationError("A file or folder with that name already exists")
        assertTrue(fixture.note.isFile)
        assertTrue(fixture.report.isFile)

        // Valid name succeeds and persists to disk.
        editName.replaceName("fixed.md")
        editName.submit()
        home.awaitFile("fixed.md")
        assertFalse(fixture.note.exists())
        assertTrue(fixture.file("Documents/fixed.md").isFile)
    }

    @Test
    fun shareActionLaunchesSendChooserWithFileProviderUri() {
        registerSendHandler()
        home.awaitFile("one.txt")
        home.focusFiles()

        // Recent tab focuses one.txt -> * -> Share (2).
        actions.openWithStarAwaitingList()
        actions.focusList()
        actions.waitForIdle()
        actions.chooseShare()

        hardware.awaitActivityStarted()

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
        home.awaitFile("one.txt")
        actions.assertListAbsent()
    }

    @Test
    fun heldHardwareKeyStreamsCollapseToSingleAction() {
        registerViewHandler()
        home.awaitFile("one.txt")
        home.focusFiles()

        // Held * stream: DOWN(0), DOWN(1), DOWN(2), DOWN(3), UP(3) pushes Actions only once.
        hardware.holdStar(repeats = 3)
        waitForTag("actions-list")
        back()
        home.awaitFile("one.txt")
        actions.assertListAbsent()

        // Held # stream pushes Search only once.
        home.focusFiles()
        hardware.holdPound(repeats = 3)
        search.awaitField()
        back()
        home.awaitFile("one.txt")
        search.assertFieldAbsent()

        // Held Call stream starts at most one chooser.
        home.focusFiles()
        hardware.holdCall(repeats = 3)
        hardware.awaitActivityStarted()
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
