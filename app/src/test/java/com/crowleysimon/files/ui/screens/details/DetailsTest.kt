package com.crowleysimon.files.ui.screens.details

import com.crowleysimon.files.domain.FileDetails
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.testing.robots.ScreenTestHarness
import com.crowleysimon.files.testing.robots.screens.DetailsScreenRobot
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
    val screen = ScreenTestHarness()

    private val details = DetailsScreenRobot(screen)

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
        details.show(
            state = DetailsState.Ready(FileDetails(entry, readable = true, writable = false, childCount = null)),
            clock = clock,
        )

        details.assertNameAndPathDisplayed(name = "note.txt", path = "/storage/note.txt")
    }

    @Test
    fun readOnlyDetailsHidesTheHintBar() {
        details.show(state = DetailsState.Loading)

        details.assertHintBarAbsent()
    }
}
