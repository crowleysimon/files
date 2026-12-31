package com.crowleysimon.files.ui.screens.actions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.crowleysimon.family.ui.components.DpadList
import com.crowleysimon.family.ui.components.EmptyState
import com.crowleysimon.family.ui.components.FocusableRow
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.components.SoftkeyBar
import com.crowleysimon.family.ui.icons.FamilyIcons
import com.crowleysimon.family.ui.input.numberedSemantics
import com.crowleysimon.family.ui.input.shortcutNumberFor
import com.crowleysimon.files.R
import com.crowleysimon.files.ui.nav.AppController
import com.crowleysimon.files.ui.nav.HardwareKey

@Composable
fun ActionsScreen(
    items: List<ActionItem>,
    onAction: (ActionId) -> Unit,
    controller: AppController? = null,
) {
    var selected by rememberSaveable(items) { mutableIntStateOf(0) }
    val owner = remember { Any() }
    val latestItems by rememberUpdatedState(items)
    val latestSelected by rememberUpdatedState(selected)
    val latestOnAction by rememberUpdatedState(onAction)
    DisposableEffect(controller) {
        controller?.setKeyOverride(owner) { key ->
            if (key == HardwareKey.Call) {
                latestItems.getOrNull(latestSelected)?.let {
                    latestOnAction(it.id)
                    true
                } ?: false
            } else {
                false
            }
        }
        onDispose { controller?.clearKeyOverride(owner) }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.title_actions))
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (items.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.common_none),
                    icon = FamilyIcons.FileGeneric,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                DpadList(
                    items = items,
                    keyOf = { it.id },
                    selectedIndex = selected,
                    onSelectedIndexChange = { selected = it },
                    onConfirm = { onAction(it.id) },
                    numberedItems = items.size,
                    modifier = Modifier.fillMaxSize().testTag("actions-list"),
                    row = { item, focused ->
                        val index = items.indexOf(item)
                        val label = stringResource(item.labelRes)
                        FocusableRow(
                            focused = focused,
                            shortcutNumber = shortcutNumberFor(index),
                            hideShortcutSemantics = true,
                            onClick = { onAction(item.id) },
                            modifier = Modifier.testTag("action-${item.id}"),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = if (item.destructive) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.numberedSemantics(index, label),
                            )
                        }
                    },
                )
            }
        }
        SoftkeyBar()
    }
}
