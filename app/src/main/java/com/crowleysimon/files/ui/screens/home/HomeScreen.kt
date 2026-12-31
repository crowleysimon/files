package com.crowleysimon.files.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crowleysimon.family.ui.components.EmptyState
import com.crowleysimon.family.ui.components.FocusableRow
import com.crowleysimon.family.ui.components.HomeTabs
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.components.SectionHeader
import com.crowleysimon.family.ui.components.Softkey
import com.crowleysimon.family.ui.components.SoftkeyBar
import com.crowleysimon.family.ui.icons.FamilyIcons
import com.crowleysimon.family.ui.input.isInitialPress
import com.crowleysimon.family.ui.input.numberShortcut
import com.crowleysimon.family.ui.theme.FamilyTheme
import com.crowleysimon.files.R
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.FileKind
import com.crowleysimon.files.domain.Format
import com.crowleysimon.files.domain.MimeTypes
import com.crowleysimon.files.domain.PickerRequest
import com.crowleysimon.files.domain.RecentFile
import com.crowleysimon.files.domain.RecentGroup
import com.crowleysimon.files.domain.RecentPeriod
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.domain.StorageShortcut
import java.time.Clock

data class HomeUiState(
    val tab: HomeTab = HomeTab.RECENT,
    val folderPath: String? = null,
    val groups: List<RecentGroup> = emptyList(),
    val folder: List<FileEntry> = emptyList(),
    val roots: List<StorageRoot> = emptyList(),
    val shortcuts: List<StorageShortcut> = emptyList(),
    val selection: Set<String> = emptySet(),
    val selectionMode: Boolean = false,
    val loading: Boolean = false,
    val picker: PickerRequest = PickerRequest(),
    val errorText: String? = null,
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onTabChange: (HomeTab) -> Unit,
    onOpenRecent: (RecentFile) -> Unit,
    onOpenEntry: (FileEntry) -> Unit,
    onOpenLocation: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectionActions: () -> Unit,
    onDeliverSelection: () -> Unit,
    onActions: (targetPath: String?, isDirectory: Boolean, isRoot: Boolean) -> Unit,
    onSearch: (String?) -> Unit,
    onBack: (() -> Unit)? = null,
    onFocusedRow: (HomeRow?) -> Unit = {},
    clock: Clock = Clock.systemDefaultZone(),
) {
    val periodTitles = mapOf(
        RecentPeriod.TODAY to stringResource(R.string.recent_today),
        RecentPeriod.YESTERDAY to stringResource(R.string.recent_yesterday),
        RecentPeriod.THIS_WEEK to stringResource(R.string.recent_this_week),
        RecentPeriod.EARLIER to stringResource(R.string.recent_earlier),
    )
    val emptyTitle = when {
        state.picker.isPicker -> stringResource(R.string.picker_no_files)
        state.tab == HomeTab.RECENT -> stringResource(R.string.home_recent_empty)
        else -> stringResource(R.string.home_folder_empty)
    }
    val emptyHint = when {
        state.picker.isPicker -> stringResource(R.string.picker_no_files_hint)
        state.tab == HomeTab.RECENT -> stringResource(R.string.home_recent_empty_hint)
        else -> stringResource(R.string.home_folder_empty_hint)
    }
    val shortcutsTitle = stringResource(R.string.home_shortcuts)
    val storageTitle = stringResource(R.string.home_locations)
    val rows = remember(
        state.tab,
        state.folderPath,
        state.groups,
        state.folder,
        state.roots,
        state.shortcuts,
        state.picker.isPicker,
        emptyTitle,
        emptyHint,
        shortcutsTitle,
        storageTitle,
    ) {
        buildRows(
            state = state,
            periodTitles = periodTitles,
            emptyTitle = emptyTitle,
            emptyHint = emptyHint,
            shortcutsTitle = shortcutsTitle,
            storageTitle = storageTitle,
        )
    }
    val showShortcuts = state.tab == HomeTab.FILES && state.folderPath == null && !state.picker.isPicker
    val shortcutNumbers = remember(rows, showShortcuts) {
        if (!showShortcuts) {
            emptyMap()
        } else {
            val map = HashMap<Int, Int>()
            var n = 1
            rows.forEachIndexed { index, row ->
                if (row.isSelectable() && n <= 9) {
                    map[index] = n++
                }
            }
            map
        }
    }
    var selectedIndex by rememberSaveable(state.tab, state.folderPath) {
        mutableIntStateOf(rows.indexOfFirst { it.isSelectable() }.coerceAtLeast(0))
    }
    var selectionMoved by remember { mutableStateOf(false) }
    var previousSelectedIndex by remember { mutableIntStateOf(selectedIndex) }
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val selectedRow = rows.getOrNull(selectedIndex)
        ?.takeIf { it.isSelectable() }
        ?: rows.firstOrNull { it.isSelectable() }
    val callHint = when {
        state.selectionMode && state.picker.isPicker && state.picker.allowMultiple ->
            stringResource(R.string.hint_return)
        state.selectionMode -> stringResource(R.string.hint_actions)
        selectedRow is HomeRow.Location ||
            (selectedRow is HomeRow.File && selectedRow.entry.isDirectory) ->
            stringResource(R.string.hint_open_folder)
        state.picker.isPicker -> stringResource(R.string.hint_select)
        else -> stringResource(R.string.hint_open)
    }

    fun select(index: Int) {
        selectedIndex = index
        selectionMoved = true
    }

    fun move(direction: Int) {
        if (rows.isEmpty()) return
        val selectable = rows.selectableIndexes()
        if (selectable.isEmpty()) return
        val current = selectable.indexOf(selectedIndex).let { if (it < 0) 0 else it }
        val next = (current + direction).mod(selectable.size)
        select(selectable[next])
    }

    fun activate(row: HomeRow?) {
        if (row == null) return
        val path = rows.pathFor(row)
        val directoryRow = row is HomeRow.Location || (row is HomeRow.File && row.entry.isDirectory)
        val selectable = row !is HomeRow.Location && !(state.picker.isPicker && directoryRow)
        if (state.selectionMode && path != null && selectable) {
            onToggleSelection(path)
            return
        }
        when (row) {
            is HomeRow.Recent -> onOpenRecent(row.file)
            is HomeRow.File -> onOpenEntry(row.entry)
            is HomeRow.Location -> onOpenLocation(row.path)
            else -> Unit
        }
    }

    fun handleActions() {
        if (state.selectionMode) {
            onSelectionActions()
            return
        }
        when (val row = selectedRow) {
            is HomeRow.Recent -> onActions(row.file.path, false, false)
            is HomeRow.File -> onActions(row.entry.path, row.entry.isDirectory, false)
            is HomeRow.Location -> onActions(row.path, true, true)
            else -> onActions(null, false, state.folderPath == null)
        }
    }

    fun primaryAction() {
        when {
            state.picker.isPicker && state.picker.allowMultiple && state.selectionMode -> {
                onDeliverSelection()
            }
            state.selectionMode -> onSelectionActions()
            else -> activate(selectedRow)
        }
    }

    fun searchHere() {
        onSearch(if (state.tab == HomeTab.FILES) state.folderPath else null)
    }

    fun switchTab(direction: Int) {
        onTabChange(if (direction < 0) HomeTab.RECENT else HomeTab.FILES)
    }

    LaunchedEffect(rows) {
        if (rows.isNotEmpty() && (selectedIndex !in rows.indices || !rows[selectedIndex].isSelectable())) {
            selectedIndex = rows.indexOfFirst { it.isSelectable() }.coerceAtLeast(0)
        }
    }
    LaunchedEffect(rows.size, selectedIndex) {
        val previous = previousSelectedIndex
        previousSelectedIndex = selectedIndex
        // The first selection is only the list's starting point: scrolling it to the
        // top edge would hide the header of the group it belongs to. Afterwards only
        // move the list when the focused row has actually left the viewport, and leave
        // one item of context on the edge we are moving towards.
        if (rows.isEmpty() || !selectionMoved) return@LaunchedEffect
        val target = selectedIndex.takeIf { rows.getOrNull(it)?.isSelectable() == true }
            ?: return@LaunchedEffect
        val layout = listState.layoutInfo
        val visible = layout.visibleItemsInfo
        if (visible.isEmpty()) return@LaunchedEffect
        val targetInfo = visible.firstOrNull { it.index == target }
        val fullyVisible = targetInfo != null &&
            targetInfo.offset >= layout.viewportStartOffset &&
            targetInfo.offset + targetInfo.size <= layout.viewportEndOffset
        if (fullyVisible) return@LaunchedEffect
        // One step onto a row that is already at least partly in the viewport must
        // not re-pin the list: keep the first visible row so the surrounding group
        // headers stay put. Jumps and wraps still scroll a distant target into view.
        val selectable = rows.selectableIndexes()
        val from = selectable.indexOf(previous)
        val to = selectable.indexOf(target)
        val stepped = from >= 0 && to >= 0 && (to == from + 1 || to == from - 1)
        if (targetInfo != null && stepped) return@LaunchedEffect
        val margin = 1
        val anchor = if (target > visible.last().index) {
            target - (visible.size - 1 - margin).coerceAtLeast(0)
        } else {
            target - margin
        }
        // Leave one row of context below a downward move, but only when there is
        // room for it: near the end of the list scroll the target itself so the
        // focused row is never left partly under the hint bar.
        val lastAnchor = (rows.lastIndex - visible.size + 1).coerceAtLeast(0)
        val scrollTo = if (target > visible.last().index && anchor > lastAnchor) target else anchor
        listState.animateScrollToItem(scrollTo.coerceIn(0, rows.lastIndex))
    }
    SideEffect { onFocusedRow(selectedRow) }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = when {
                state.picker.isPicker -> state.picker.title ?: stringResource(
                    if (state.picker.allowMultiple) R.string.picker_many else R.string.picker_one,
                )
                else -> stringResource(R.string.app_name)
            },
            subtitle = when {
                state.selectionMode -> pluralStringResource(
                    R.plurals.home_selected_count,
                    state.selection.size,
                    state.selection.size,
                )
                state.tab == HomeTab.FILES && state.folderPath != null -> Format.displayPath(state.folderPath)
                else -> null
            },
        )
        HomeTabs(
            labels = listOf(
                stringResource(R.string.title_recent),
                stringResource(R.string.title_files),
            ),
            selectedIndex = if (state.tab == HomeTab.RECENT) 0 else 1,
            onSelect = { index -> onTabChange(if (index == 0) HomeTab.RECENT else HomeTab.FILES) },
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("home-list")
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val number = event.key.numberShortcut()
                    if (number != null && showShortcuts) {
                        if (!isInitialPress(event.nativeKeyEvent.repeatCount)) return@onPreviewKeyEvent true
                        val target = rows.nthSelectableIndex(number) ?: return@onPreviewKeyEvent false
                        select(target)
                        return@onPreviewKeyEvent true
                    }
                    when (event.key) {
                        Key.DirectionUp -> {
                            move(-1)
                            true
                        }
                        Key.DirectionDown -> {
                            move(1)
                            true
                        }
                        Key.DirectionLeft -> {
                            switchTab(-1)
                            true
                        }
                        Key.DirectionRight -> {
                            switchTab(1)
                            true
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            if (isInitialPress(event.nativeKeyEvent.repeatCount)) activate(selectedRow)
                            true
                        }
                        Key.Call -> {
                            if (isInitialPress(event.nativeKeyEvent.repeatCount)) {
                                when {
                                    state.picker.isPicker && state.picker.allowMultiple &&
                                        state.selectionMode -> onDeliverSelection()
                                    state.selectionMode -> onSelectionActions()
                                    else -> activate(selectedRow)
                                }
                            }
                            true
                        }
                        Key.Multiply -> {
                            if (isInitialPress(event.nativeKeyEvent.repeatCount)) handleActions()
                            true
                        }
                        Key.Pound -> {
                            if (isInitialPress(event.nativeKeyEvent.repeatCount)) {
                                onSearch(if (state.tab == HomeTab.FILES) state.folderPath else null)
                            }
                            true
                        }
                        else -> false
                    }
                },
        ) {
            if (state.errorText != null) {
                Text(
                    text = state.errorText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp),
                )
            } else if (state.loading && rows.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                        val shortcut = shortcutNumbers[index]
                        when (row) {
                            is HomeRow.Header -> SectionHeader(row.title)
                            is HomeRow.Recent -> RecentRow(
                                file = row.file,
                                focused = index == selectedIndex,
                                selected = row.file.path in state.selection,
                                shortcut = shortcut,
                                clock = clock,
                                onClick = { activate(row) },
                            )
                            is HomeRow.Location -> LocationRow(
                                row = row,
                                focused = index == selectedIndex,
                                shortcut = shortcut,
                                onClick = { activate(row) },
                            )
                            is HomeRow.File -> FileRow(
                                entry = row.entry,
                                focused = index == selectedIndex,
                                selected = row.entry.path in state.selection,
                                shortcut = shortcut,
                                clock = clock,
                                onClick = { activate(row) },
                            )
                            is HomeRow.Empty -> EmptyState(
                                title = row.title,
                                subtitle = row.hint,
                                icon = FamilyIcons.Folder,
                                modifier = Modifier.fillParentMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        SoftkeyBar(
            left = Softkey("Call", callHint, onClick = ::primaryAction),
            center = Softkey(
                "✱",
                stringResource(
                    if (state.picker.isPicker && !state.picker.allowMultiple) {
                        R.string.hint_details
                    } else {
                        R.string.hint_actions
                    },
                ),
                onClick = ::handleActions,
            ),
            right = if (state.selectionMode && onBack != null) {
                Softkey("Back", stringResource(R.string.hint_clear), onClick = onBack)
            } else {
                Softkey("#", stringResource(R.string.hint_search), onClick = ::searchHere)
            },
        )
    }
}

@Composable
private fun RecentRow(
    file: RecentFile,
    focused: Boolean,
    selected: Boolean,
    shortcut: Int?,
    clock: Clock,
    onClick: () -> Unit,
) {
    val folder = Format.displayPath(file.parentPath)
    val meta = buildString {
        if (folder.isNotEmpty()) {
            append(folder)
            append(" · ")
        }
        append(Format.bytes(file.size))
        append(" · ")
        append(Format.recentWhen(file.sortAt, clock, stringResource(R.string.recent_yesterday)))
    }
    FocusableRow(focused = focused, shortcutNumber = shortcut, onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    imageVector = FamilyIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(16.dp)
                        .testTag("selection-check"),
                )
            }
            TypeIcon(fileIconForName(file.name, false))
        }
    }
}

@Composable
private fun FileRow(
    entry: FileEntry,
    focused: Boolean,
    selected: Boolean,
    shortcut: Int?,
    clock: Clock,
    onClick: () -> Unit,
) {
    FocusableRow(focused = focused, shortcutNumber = shortcut, onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (entry.isDirectory) {
                        stringResource(R.string.details_folder)
                    } else {
                        "${Format.bytes(entry.size)} · ${Format.dateTime(entry.modifiedAt, clock)}"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    imageVector = FamilyIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(16.dp)
                        .testTag("selection-check"),
                )
            }
            TypeIcon(fileIconForEntry(entry))
        }
    }
}

@Composable
private fun LocationRow(
    row: HomeRow.Location,
    focused: Boolean,
    shortcut: Int?,
    onClick: () -> Unit,
) {
    FocusableRow(focused = focused, shortcutNumber = shortcut, onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.label,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = Format.displayPath(row.detail)
                if (subtitle.isNotEmpty() && !subtitle.equals(row.label, ignoreCase = true)) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TypeIcon(FamilyIcons.Folder)
        }
    }
}

@Composable
private fun TypeIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = FamilyTheme.colors.textSecondary,
        modifier = Modifier.size(18.dp),
    )
}

internal fun fileIconForEntry(entry: FileEntry): androidx.compose.ui.graphics.vector.ImageVector =
    when (MimeTypes.kind(entry)) {
        FileKind.FOLDER -> FamilyIcons.Folder
        FileKind.IMAGE -> FamilyIcons.FileImage
        FileKind.VIDEO -> FamilyIcons.FileVideo
        FileKind.AUDIO -> FamilyIcons.FileAudio
        FileKind.ARCHIVE -> FamilyIcons.Archive
        FileKind.TEXT, FileKind.PDF, FileKind.DOCUMENT -> FamilyIcons.FileText
        FileKind.APK, FileKind.FILE -> FamilyIcons.FileGeneric
    }

private fun fileIconForName(name: String, isDirectory: Boolean): androidx.compose.ui.graphics.vector.ImageVector =
    fileIconForEntry(
        FileEntry(
            name = name,
            path = name,
            isDirectory = isDirectory,
            size = 0L,
            modifiedAt = 0L,
            addedAt = 0L,
            mimeType = MimeTypes.forName(name),
            isHidden = false,
        ),
    )

private fun buildRows(
    state: HomeUiState,
    periodTitles: Map<RecentPeriod, String>,
    emptyTitle: String,
    emptyHint: String,
    shortcutsTitle: String,
    storageTitle: String,
): List<HomeRow> {
    val rows = mutableListOf<HomeRow>()
    when (state.tab) {
        HomeTab.RECENT -> {
            state.groups.forEach { group ->
                rows += HomeRow.Header(periodTitles.getValue(group.period), "period:${group.period}")
                group.files.forEach { rows += HomeRow.Recent(it) }
            }
            if (state.groups.isEmpty()) rows += HomeRow.Empty(emptyTitle, emptyHint)
        }
        HomeTab.FILES -> {
            if (state.folderPath == null) {
                if (state.shortcuts.isNotEmpty()) {
                    rows += HomeRow.Header(shortcutsTitle, "shortcuts")
                    state.shortcuts.forEach { shortcut ->
                        rows += HomeRow.Location(shortcut.label, shortcut.path, shortcut.path)
                    }
                }
                if (state.roots.isNotEmpty()) {
                    rows += HomeRow.Header(storageTitle, "roots")
                    state.roots.forEach { root ->
                        rows += HomeRow.Location(
                            label = root.label,
                            path = root.path,
                            detail = root.path,
                            removable = root.removable,
                        )
                    }
                }
                if (rows.isEmpty()) rows += HomeRow.Empty(emptyTitle, emptyHint)
            } else {
                state.folder.forEach { rows += HomeRow.File(it) }
                if (state.folder.isEmpty()) rows += HomeRow.Empty(emptyTitle, emptyHint)
            }
        }
    }
    return rows
}
