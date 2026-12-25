package com.crowleysimon.files.ui.screens.search

import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.testing.robots.searchscreen.SearchScreenRobot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchScreenTest {
    @get:Rule
    val search = SearchScreenRobot()

    @Test
    fun hardwareDigitsAreLiteralCharactersInTheQuery() {
        search.renderEditable("podnews")

        search.enterHardwareDigitTwo()
        search.assertQuery("podnews2")
    }

    @Test
    fun downSubmitsAndHandsFocusToResultsWhileUpReturnsToTheField() {
        search.renderStatic("note", results = listOf(search.result))

        search.focusSearchField()
        search.moveDownToResults()
        search.assertSubmitted(1)
        search.assertResultsFocused()

        search.moveUpToSearchField()
        search.assertSearchFieldFocused()
    }

    @Test
    fun fieldHintsNameBackEraseWhileTextRemainsAndEraseOnTap() {
        search.renderEditable("note", withBackHandler = true)

        search.assertTextExists("Erase")
        search.clickBackHint()
        search.assertQuery("not")

        search.clearQuery()
        search.assertTextExists("Close")
        search.clickBackHint()
        search.assertBacked(1)
    }

    @Test
    fun resultsHintSubmitsAndMovesFocusToTheResults() {
        search.renderStatic("note", results = listOf(search.result))

        search.clickResultsHint()
        search.assertSubmitted(1)
        search.assertResultsFocused()
        search.assertTagExists("hint-✱")
        search.assertTagExists("hint-▲")
        search.assertTagAbsent("hint-OK")
        search.assertTagAbsent("hint-Back")
    }

    @Test
    fun hardwareBackErasesQueryWhileTextRemainsThenCloses() {
        search.renderEditable("note", withBackHandler = true)

        search.assertSearchFieldFocused()
        search.setImeVisible(false)
        search.assertTextExists("Erase")

        search.pressHardwareBack()
        search.assertQuery("not")
        search.pressHardwareBack()
        search.assertQuery("no")
        search.pressHardwareBack()
        search.assertQuery("n")
        search.pressHardwareBack()
        search.assertQuery("")

        search.assertTextExists("Close")
        search.pressHardwareBack()
        search.assertBacked(1)
    }

    @Test
    fun backHintNamesEraseWhileTextRemainsEvenWithTheImeUp() {
        search.renderEditable("note", withBackHandler = true)

        // TT9 on the F25 maps Back to its backspace key, so hardware Back
        // erases while text remains instead of hiding the IME. The hint must
        // name that, and tapping it is the fallback for the swallowed press.
        search.setImeVisible(true)
        search.assertTextExists("Erase")
        search.assertTextAbsent("Close")
        search.clickBackHint()
        search.assertQuery("not")

        search.clearQuery()
        search.assertTextExists("Close")
        search.assertTextAbsent("Erase")
        search.clickBackHint()
        search.assertBacked(1)
    }

    @Test
    fun failureAndTruncationAreNotDisplayedAsAnEmptyResultSet() {
        search.renderStatic(
            query = "file",
            results = emptyList(),
            error = ListingError.Unavailable,
            truncated = true,
        )

        search.assertTextExists("Storage or MediaStore is unavailable")
        search.assertTextExists("Not all files were searched; the result limit or folder depth was reached.")
        search.assertTextAbsent("No files match")
    }
}
