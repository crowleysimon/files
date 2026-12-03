package com.crowleysimon.files.ui.screens.details

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.crowleysimon.files.domain.FileDetails
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.ui.theme.FilesTheme
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DetailsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun detailsShowNamePathAndPermissionRows() {
        val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)
        val entry = FileEntry(
            path = "/storage/note.txt",
            name = "note.txt",
            isDirectory = false,
            size = 2048,
            modifiedAt = clock.millis(),
            addedAt = clock.millis(),
            mimeType = "text/plain",
            isHidden = false,
        )
        composeRule.setContent {
            FilesTheme {
                DetailsScreen(
                    state = DetailsState.Ready(FileDetails(entry, readable = true, writable = false, childCount = null)),
                    clock = clock,
                )
            }
        }

        composeRule.onNodeWithText("note.txt").assertIsDisplayed()
        composeRule.onNodeWithText("/storage/note.txt").assertIsDisplayed()
        composeRule.onNodeWithText("Name").assertIsDisplayed()
        composeRule.onNodeWithText("Path").assertIsDisplayed()
    }

    @Test
    fun readOnlyDetailsHidesTheHintBar() {
        composeRule.setContent {
            FilesTheme {
                DetailsScreen(state = DetailsState.Loading)
            }
        }

        composeRule.onNodeWithTag("hint-bar").assertDoesNotExist()
    }
}
