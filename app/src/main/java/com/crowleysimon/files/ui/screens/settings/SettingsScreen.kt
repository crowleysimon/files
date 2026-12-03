package com.crowleysimon.files.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.crowleysimon.files.R
import com.crowleysimon.files.data.FilesSettings
import com.crowleysimon.files.domain.HintBarStyle
import com.crowleysimon.files.domain.SortMode
import com.crowleysimon.files.domain.ThemeMode
import com.crowleysimon.family.ui.components.DpadList
import com.crowleysimon.family.ui.components.FocusableRow
import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.family.ui.components.HintBar
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.input.numberedSemantics
import com.crowleysimon.family.ui.input.shortcutNumberFor

enum class SettingsId {
    SORT,
    ORDER,
    HIDDEN,
    HINT_BAR,
    ACCESS,
    STORAGE,
    THEME,
    FOLLOW_FAMILY,
    ABOUT,
}

data class SettingsItem(
    val id: SettingsId,
    val label: String,
    val value: String = "",
    val cycleable: Boolean,
)

@Composable
fun SettingsScreen(
    settings: FilesSettings,
    hasAccess: Boolean,
    versionName: String,
    onCycle: (SettingsId, forward: Boolean) -> Unit,
    onOpenAccess: () -> Unit,
    onOpenStorage: () -> Unit,
    hasAppearanceOverride: Boolean = false,
    onFollowFamily: () -> Unit = {},
) {
    val sortLabel = when (settings.sortMode) {
        SortMode.NAME -> stringResource(R.string.settings_sort_name)
        SortMode.DATE -> stringResource(R.string.settings_sort_date)
        SortMode.SIZE -> stringResource(R.string.settings_sort_size)
        SortMode.TYPE -> stringResource(R.string.settings_sort_type)
    }
    val orderLabel = stringResource(
        if (settings.sortAscending) R.string.settings_order_ascending else R.string.settings_order_descending,
    )
    val hiddenLabel = stringResource(
        if (settings.showHidden) R.string.settings_hidden_on else R.string.settings_hidden_off,
    )
    val hintLabel = when (settings.hintBarStyle) {
        HintBarStyle.DEFAULT -> stringResource(R.string.settings_hint_full)
        HintBarStyle.COMPACT -> stringResource(R.string.settings_hint_compact)
        HintBarStyle.OFF -> stringResource(R.string.settings_hint_off)
    }
    val themeLabel = when (settings.themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
    }
    val accessLabel = stringResource(
        if (hasAccess) R.string.common_allowed else R.string.common_not_allowed,
    )
    val items = buildList {
        add(SettingsItem(SettingsId.SORT, stringResource(R.string.settings_sort, sortLabel), cycleable = true))
        add(SettingsItem(SettingsId.ORDER, stringResource(R.string.settings_order, orderLabel), cycleable = true))
        add(SettingsItem(SettingsId.HIDDEN, stringResource(R.string.settings_hidden, hiddenLabel), cycleable = true))
        add(SettingsItem(SettingsId.HINT_BAR, stringResource(R.string.settings_hint_bar, hintLabel), cycleable = true))
        add(SettingsItem(SettingsId.ACCESS, stringResource(R.string.settings_access, accessLabel), cycleable = false))
        add(SettingsItem(SettingsId.STORAGE, stringResource(R.string.settings_storage), cycleable = false))
        add(SettingsItem(SettingsId.THEME, stringResource(R.string.settings_theme, themeLabel), cycleable = true))
        if (hasAppearanceOverride) {
            add(SettingsItem(SettingsId.FOLLOW_FAMILY, stringResource(R.string.settings_follow_family), cycleable = false))
        }
        add(SettingsItem(SettingsId.ABOUT, stringResource(R.string.settings_about, versionName), cycleable = false))
    }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) selected = selected.coerceIn(0, items.lastIndex)
    }

    fun activate(item: SettingsItem) {
        when (item.id) {
            SettingsId.ACCESS -> onOpenAccess()
            SettingsId.STORAGE -> onOpenStorage()
            SettingsId.FOLLOW_FAMILY -> onFollowFamily()
            SettingsId.ABOUT -> Unit
            else -> onCycle(item.id, true)
        }
    }

    fun cycleSelected(forward: Boolean) {
        items.getOrNull(selected)?.takeIf { it.cycleable }?.let { onCycle(it.id, forward) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.title_settings))
        DpadList(
            items = items,
            keyOf = { it.id },
            selectedIndex = selected,
            onSelectedIndexChange = { selected = it },
            onConfirm = ::activate,
            onHorizontal = { direction ->
                val item = items.getOrNull(selected)
                if (item?.cycleable == true) {
                    onCycle(item.id, direction > 0)
                    true
                } else {
                    false
                }
            },
            numberedItems = items.size,
            modifier = Modifier
                .weight(1f)
                .testTag("settings-list"),
            row = { item, focused ->
                val index = items.indexOf(item)
                FocusableRow(
                    focused = focused,
                    shortcutNumber = shortcutNumberFor(index),
                    hideShortcutSemantics = true,
                    onClick = { activate(item) },
                    modifier = Modifier.testTag("settings-row-${item.id}"),
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.numberedSemantics(index, item.label),
                    )
                    if (item.id == SettingsId.ACCESS) {
                        Text(
                            text = if (hasAccess) {
                                stringResource(R.string.permission_granted)
                            } else {
                                stringResource(R.string.permission_not_granted)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
        )
        Text(
            text = stringResource(R.string.settings_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        val selectedItem = items.getOrNull(selected)
        HintBar(
            hints = if (selectedItem?.cycleable == true) {
                listOf(Hint("◀▶", stringResource(R.string.hint_toggle), onClick = { cycleSelected(true) }))
            } else {
                emptyList()
            },
        )
    }
}
