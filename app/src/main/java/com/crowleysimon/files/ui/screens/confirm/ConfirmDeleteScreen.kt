package com.crowleysimon.files.ui.screens.confirm

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.crowleysimon.family.ui.components.ConfirmDialog
import com.crowleysimon.files.R
import java.io.File

@Composable
fun ConfirmDeleteScreen(
    paths: List<String>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val message = if (paths.size == 1) {
        stringResource(R.string.delete_message_one, File(paths.first()).name)
    } else {
        pluralStringResource(R.plurals.delete_message_many, paths.size, paths.size)
    } + "\n\n" + stringResource(R.string.delete_warning)
    ConfirmDialog(
        title = stringResource(R.string.title_delete),
        message = message,
        confirmLabel = stringResource(R.string.common_delete),
        cancelLabel = stringResource(R.string.common_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
