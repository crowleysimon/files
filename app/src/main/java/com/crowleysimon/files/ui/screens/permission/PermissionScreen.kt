package com.crowleysimon.files.ui.screens.permission

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.crowleysimon.files.R
import com.crowleysimon.family.ui.components.FocusableRow
import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.family.ui.components.HintBar
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.input.isInitialPress

@Composable
fun PermissionScreen(
    hasAccess: Boolean,
    onOpenSettings: () -> Unit,
) {
    val settingsFocus = remember { FocusRequester() }
    val rationaleFocus = remember { FocusRequester() }
    val rationaleScroll = rememberScrollState()
    var settingsFocused by remember { mutableStateOf(false) }
    // The hint bar can be switched off, so the action must own focus itself.
    // The host window can take a frame or two to accept focus; re-request
    // briefly so the button is focused as soon as the screen is shown.
    LaunchedEffect(settingsFocus) {
        repeat(3) {
            settingsFocus.requestFocus()
            withFrameNanos { }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("permission-screen")
            .onPreviewKeyEvent { event ->
                when (event.key) {
                    Key.Call, Key.DirectionCenter, Key.Enter -> {
                        if (event.type == KeyEventType.KeyDown &&
                            isInitialPress(event.nativeKeyEvent.repeatCount)
                        ) {
                            onOpenSettings()
                        }
                        true
                    }

                    else -> false
                }
            },
    ) {
        ScreenHeader(title = stringResource(R.string.title_permission))
        Column(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (hasAccess) R.string.permission_granted else R.string.permission_not_granted,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(12.dp))
            FocusableRow(
                focused = settingsFocused,
                onClick = onOpenSettings,
                modifier = Modifier
                    .focusRequester(settingsFocus)
                    .onFocusChanged { settingsFocused = it.isFocused }
                    .focusable()
                    // The prose can be taller than the gate; D-pad Down must
                    // hand focus to it so the keypad can read the rest.
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                            rationaleFocus.requestFocus()
                            true
                        } else {
                            false
                        }
                    }
                    .testTag("permission-open-settings"),
            ) {
                Text(
                    text = stringResource(R.string.permission_grant),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.permission_instruction),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Long prose sits below the status and action so the gate still
            // works on narrow, short screens; it scrolls instead of pushing
            // the status off the bottom of the display.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .focusRequester(rationaleFocus)
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val step = (rationaleScroll.viewportSize * 2 / 3).coerceAtLeast(1)
                        when (event.key) {
                            Key.DirectionDown ->
                                rationaleScroll.dispatchRawDelta(step.toFloat()) != 0f

                            Key.DirectionUp -> {
                                if (rationaleScroll.value > 0) {
                                    rationaleScroll.dispatchRawDelta(-step.toFloat())
                                    true
                                } else {
                                    settingsFocus.requestFocus()
                                    true
                                }
                            }

                            else -> false
                        }
                    }
                    .verticalScroll(rationaleScroll)
                    .testTag("permission-rationale"),
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.permission_rationale_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.permission_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.permission_rationale_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        HintBar(
            hints = listOf(
                Hint("Call", stringResource(R.string.permission_grant), onClick = onOpenSettings),
            ),
        )
    }
}
