package com.crowleysimon.files.ui.screens.operation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import com.crowleysimon.files.R
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.data.OperationReport
import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.family.ui.components.HintBar
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.input.isInitialPress

@Composable
fun OperationScreen(
    state: OperationState,
    move: Boolean,
    deleting: Boolean,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val running = state is OperationState.Running
    val cancelling = state is OperationState.Cancelling
    val busy = running || cancelling
    fun finishOrCancel() {
        if (running) onCancel()
        else if (!busy) onDone()
    }

    BackHandler { finishOrCancel() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(modifier = Modifier.fillMaxSize().testTag("operation-screen").focusRequester(focusRequester)
        .focusable().onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (event.key == Key.Call || event.key == Key.DirectionCenter || event.key == Key.Enter) {
                if (isInitialPress(event.nativeKeyEvent.repeatCount)) finishOrCancel()
                true
            } else false
        }) {
        ScreenHeader(title = stringResource(R.string.title_operation))
        Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            when (state) {
                OperationState.Idle -> Text(stringResource(R.string.home_loading))
                is OperationState.Running -> RunningContent(state, move, deleting)
                is OperationState.Cancelling -> {
                    Text(stringResource(R.string.operation_cancelling), style = MaterialTheme.typography.titleSmall)
                    RunningContent(OperationState.Running(state.done, state.total, state.current), move, deleting)
                }
                is OperationState.Done -> DoneContent(state.report)
                is OperationState.Failed -> Text(state.message ?: stringResource(R.string.operation_failed_message),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }
        HintBar(hints = when {
            cancelling -> emptyList()
            running -> listOf(Hint("OK", stringResource(R.string.hint_cancel_operation), onClick = ::finishOrCancel))
            else -> listOf(
                Hint("OK", stringResource(R.string.hint_done), onClick = ::finishOrCancel),
                Hint("Call", stringResource(R.string.hint_done), onClick = ::finishOrCancel),
            )
        })
    }
}

@Composable
private fun RunningContent(state: OperationState.Running, move: Boolean, deleting: Boolean) {
    Text(text = stringResource(when {
        deleting -> R.string.operation_deleting
        move -> R.string.operation_moving
        else -> R.string.operation_copying
    }), style = MaterialTheme.typography.titleSmall)
    Text(text = state.current, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
    LinearWavyProgressIndicator(
        progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
        modifier = Modifier.fillMaxWidth().height(10.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        amplitude = { 0.8f }, wavelength = 20.dp, waveSpeed = 12.dp,
    )
    Text(text = stringResource(R.string.operation_progress, state.done, state.total),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp))
}

private fun FileOpError.messageRes(): Int = when (this) {
    FileOpError.INVALID_NAME -> R.string.file_error_invalid_name
    FileOpError.INVALID_TARGET, FileOpError.OUTSIDE_ROOT, FileOpError.ROOT_UNAVAILABLE -> R.string.file_error_invalid_target
    FileOpError.EXISTS -> R.string.file_error_exists
    FileOpError.NOT_FOUND -> R.string.file_error_not_found
    FileOpError.NOT_WRITABLE -> R.string.file_error_not_writable
    FileOpError.IO -> R.string.file_error_io
    FileOpError.UNSUPPORTED -> R.string.file_error_unsupported
    FileOpError.UNCHANGED -> R.string.file_error_unchanged
    FileOpError.PARTIAL -> R.string.operation_partial
}

@Composable
private fun DoneContent(report: OperationReport) {
    Text(text = stringResource(if (report.cancelled) R.string.operation_cancelled else R.string.operation_done),
        style = MaterialTheme.typography.titleSmall)
    Text(text = pluralStringResource(R.plurals.operation_success_count, report.succeeded.size, report.succeeded.size),
        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
    if (report.partial.isNotEmpty()) {
        Text(text = pluralStringResource(R.plurals.operation_partial_count, report.partial.size, report.partial.size),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
    if (report.failed.isNotEmpty()) {
        Text(text = pluralStringResource(R.plurals.operation_failed_count, report.failed.size, report.failed.size),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
    (report.failed + report.partial).take(5).forEach { failure ->
        Text(text = "${failure.path.substringAfterLast('/')}: ${stringResource(failure.error.messageRes())}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}
