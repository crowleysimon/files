package com.crowleysimon.files.ui.screens.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.crowleysimon.files.R
import com.crowleysimon.files.domain.FileDetails
import com.crowleysimon.files.domain.Format
import com.crowleysimon.family.ui.components.DpadList
import com.crowleysimon.family.ui.components.EmptyState
import com.crowleysimon.family.ui.components.FocusableRow
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.components.SoftkeyBar
import com.crowleysimon.family.ui.icons.FamilyIcons
import java.time.Clock

data class DetailRow(val label: String, val value: String)

@Composable
fun DetailsScreen(
    state: DetailsState,
    clock: Clock = Clock.systemDefaultZone(),
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.title_details))
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                DetailsState.Loading -> Text(
                    text = stringResource(R.string.home_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
                DetailsState.NotFound -> EmptyState(
                    title = stringResource(R.string.details_not_found),
                    icon = FamilyIcons.FileGeneric,
                    modifier = Modifier.fillMaxSize(),
                )
                is DetailsState.Ready -> DetailList(state.details, clock, Modifier.fillMaxSize())
            }
        }
        SoftkeyBar()
    }
}

@Composable
private fun DetailList(details: FileDetails, clock: Clock, modifier: Modifier = Modifier) {
    val entry = details.entry
    val rows = buildList {
        add(DetailRow(stringResource(R.string.details_name), entry.name))
        add(DetailRow(stringResource(R.string.details_path), entry.path))
        add(DetailRow(stringResource(R.string.details_type), entry.mimeType))
        add(
            DetailRow(
                stringResource(R.string.details_size),
                if (entry.isDirectory) {
                    val count = details.childCount ?: 0
                    pluralStringResource(R.plurals.details_children, count, count)
                } else {
                    Format.bytes(entry.size)
                },
            ),
        )
        add(DetailRow(stringResource(R.string.details_modified), Format.dateTime(entry.modifiedAt, clock)))
        add(
            DetailRow(
                stringResource(R.string.details_readable),
                stringResource(if (details.readable) R.string.details_permission_yes else R.string.details_permission_no),
            ),
        )
        add(
            DetailRow(
                stringResource(R.string.details_writable),
                stringResource(if (details.writable) R.string.details_permission_yes else R.string.details_permission_no),
            ),
        )
    }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    DpadList(
        items = rows,
        keyOf = { it.label },
        selectedIndex = selected,
        onSelectedIndexChange = { selected = it },
        onConfirm = {},
        modifier = modifier,
        row = { row, focused ->
            FocusableRow(focused = focused) {
                Text(
                    text = row.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = row.value,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
    )
}
