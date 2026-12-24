package com.crowleysimon.files.ui.screens.destination

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

import androidx.compose.ui.unit.dp
import com.crowleysimon.files.R
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.data.display
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.family.ui.components.DpadList
import com.crowleysimon.family.ui.components.EmptyState
import com.crowleysimon.family.ui.components.FocusableRow
import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.family.ui.components.HintBar
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.input.isInitialPress
import com.crowleysimon.files.domain.Format

@Composable
fun DestinationScreen(
    currentPath: String,
    folders: List<FileEntry>,
    refused: Boolean,
    error: FileOpError?,
    move: Boolean,
    onOpenFolder: (String) -> Unit,
    onChooseHere: () -> Unit,
    onNewFolder: () -> Unit,
    onGoUp: () -> Boolean,
    onExit: () -> Unit,
    listingError: ListingError? = null,
) {
    val context = LocalContext.current
    LaunchedEffect(listingError) {
        listingError?.let { Toast.makeText(context, it.display(context), Toast.LENGTH_LONG).show() }
    }
    var selected by rememberSaveable(currentPath) { mutableIntStateOf(0) }
    val rows = remember(folders, refused) {
        buildList<DestinationRow> {
            // A refused destination cannot be chosen, so do not offer the
            // action at all: a focused row with no action is a trap.
            if (!refused) add(DestinationRow.ChooseHere)
            add(DestinationRow.NewFolder)
            folders.mapTo(this) { DestinationRow.Folder(it) }
        }
    }
    LaunchedEffect(rows) {
        if (selected !in rows.indices) selected = 0
    }

    fun goBack() {
        if (!onGoUp()) onExit()
    }

    BackHandler { goBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(if (move) R.string.title_destination_move else R.string.title_destination_copy),
            subtitle = Format.displayPath(currentPath),
        )
        if (refused && listingError == null) {
            Text(
                text = stringResource(R.string.destination_inside),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        listingError?.let { reason ->
            Text(
                text = reason.display(context),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        if (error != null && listingError == null) {
            Text(
                text = "Unable to confirm destination (${error.name.lowercase().replace('_', ' ')})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (folders.isEmpty() && listingError == null) {
                EmptyState(
                    title = stringResource(R.string.destination_empty),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Keep the completion (when the destination allows it) and
            // new-folder actions as leading rows so an empty destination still
            // has visible, focusable actions when the hint bar is off. Call
            // still finishes the copy from anywhere it is offered.
            DpadList(
                items = rows,
                keyOf = { it.key },
                selectedIndex = selected,
                onSelectedIndexChange = { selected = it },
                onConfirm = { row ->
                    when (row) {
                        DestinationRow.ChooseHere -> onChooseHere()
                        DestinationRow.NewFolder -> onNewFolder()
                        is DestinationRow.Folder -> onOpenFolder(row.entry.path)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("destination-list")
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.Call -> {
                                if (isInitialPress(event.nativeKeyEvent.repeatCount) && !refused) {
                                    onChooseHere()
                                }
                                true
                            }
                            Key.Multiply -> {
                                if (isInitialPress(event.nativeKeyEvent.repeatCount)) onNewFolder()
                                true
                            }
                            else -> false
                        }
                    },
                row = { row, focused ->
                    when (row) {
                        DestinationRow.ChooseHere -> FocusableRow(
                            focused = focused,
                            onClick = onChooseHere,
                        ) {
                            Text(
                                text = stringResource(
                                    if (move) R.string.hint_move_here else R.string.hint_copy_here,
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }

                        DestinationRow.NewFolder -> FocusableRow(
                            focused = focused,
                            onClick = onNewFolder,
                        ) {
                            Text(
                                text = stringResource(R.string.hint_new_folder),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }

                        is DestinationRow.Folder -> FocusableRow(
                            focused = focused,
                            onClick = { onOpenFolder(row.entry.path) },
                        ) {
                            Text(text = row.entry.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                },
            )
        }
        // The hint bar may only advertise keys that do something. While the
        // destination refuses the folder, Call has no action, so the hint is
        // dropped along with the matching row.
        val chooseHereHints = if (refused) {
            emptyList<Hint>()
        } else {
            listOf(
                Hint(
                    "Call",
                    stringResource(if (move) R.string.hint_move_here else R.string.hint_copy_here),
                    onClick = onChooseHere,
                ),
            )
        }
        HintBar(
            hints = chooseHereHints +
                Hint("✱", stringResource(R.string.hint_new_folder), onClick = onNewFolder),
        )
    }
}

private sealed interface DestinationRow {
    val key: String

    data object ChooseHere : DestinationRow {
        override val key: String = "choose-here"
    }

    data object NewFolder : DestinationRow {
        override val key: String = "new-folder"
    }

    data class Folder(val entry: FileEntry) : DestinationRow {
        override val key: String get() = "folder:${entry.path}"
    }
}

