package com.crowleysimon.files.ui.screens.editname

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.DialogProperties
import com.crowleysimon.files.R
import com.crowleysimon.files.data.FileOpError
import com.crowleysimon.files.domain.NameError
import com.crowleysimon.files.domain.NameRules
import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.family.ui.components.HintBar
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.input.isInitialPress
import com.crowleysimon.family.ui.input.literalDigit

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun EditNameScreen(
    initialName: String?,
    isDirectory: Boolean,
    saving: Boolean,
    nameError: NameError?,
    failure: FileOpError?,
    onSave: (String) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val initial = initialName.orEmpty()
    var value by rememberSaveable(initial, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
    }
    var localError by remember(initial) { mutableStateOf<NameError?>(null) }
    var fieldFocused by remember { mutableStateOf(true) }
    val fieldFocus = remember { FocusRequester() }
    val saveFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    fun type(text: String) {
        val start = value.selection.min
        val end = value.selection.max
        value = value.copy(
            text = value.text.replaceRange(start, end, text),
            selection = TextRange(start + text.length),
        )
        localError = null
    }

    fun submit() {
        if (saving) return
        val trimmed = value.text.trim()
        val validation = NameRules.validate(trimmed, originalName = initialName)
        if (validation != null) {
            localError = validation
        } else {
            localError = null
            keyboard?.hide()
            onSave(trimmed)
        }
    }

    fun erase() {
        val start = value.selection.min
        val end = value.selection.max
        val next = when {
            start != end -> value.text.removeRange(start, end)
            start > 0 -> value.text.removeRange(start - 1, start)
            else -> value.text
        }
        if (next != value.text) {
            val cursor = if (start != end) start else (start - 1).coerceAtLeast(0)
            value = TextFieldValue(next, selection = TextRange(cursor))
            localError = null
        }
    }

    fun backFromField() {
        if (value.text.isNotEmpty()) {
            erase()
        } else {
            keyboard?.hide()
            onBack?.invoke()
        }
    }

    // The target IME (TT9 with key_backspace = KEYCODE_BACK) consumes the
    // hardware Back key as a backspace, so it never reaches this handler while
    // the keyboard is up. The hint therefore names the key's real effect:
    // Erase while text remains, Close once empty. Its tap is the fallback for
    // the swallowed press, running exactly the action the label names. This
    // handler keeps Back honest on IMEs that let the key through.
    BackHandler(enabled = fieldFocused) { backFromField() }

    fun focusSave() {
        keyboard?.hide()
        saveFocus.requestFocus()
    }

    LaunchedEffect(Unit) { fieldFocus.requestFocus() }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(if (initialName == null) R.string.title_new_folder else R.string.title_rename))
        Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(if (initialName == null) R.string.edit_name_label else R.string.title_rename),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            OutlinedTextField(
                value = value,
                onValueChange = {
                    value = it
                    localError = null
                },
                singleLine = true,
                enabled = !saving,
                label = { Text(stringResource(R.string.edit_name_label)) },
                placeholder = { Text(stringResource(R.string.edit_name_placeholder)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldFocus)
                    .onFocusChanged { fieldFocused = it.isFocused }
                    // Call, *, and # are disabled in text fields (family guidelines
                    // §1). The T9 IME's key filter commits printable keys before the
                    // field's preview handler runs, so consume them on the pre-IME
                    // path too; key-up must be swallowed as well so a filter cannot
                    // commit the character on release. Digits need the same
                    // treatment: T9 would otherwise commit the mapped letter
                    // ("8" -> "t") before the preview handler can insert the literal
                    // digit, so insert it here and consume the event before the IME.
                    .onPreInterceptKeyBeforeSoftKeyboard { event ->
                        val digit = event.key.literalDigit()
                        if (digit != null) {
                            if (event.type == KeyEventType.KeyDown &&
                                isInitialPress(event.nativeKeyEvent.repeatCount)
                            ) {
                                type(digit.toString())
                            }
                            true
                        } else {
                            when (event.key) {
                                Key.Call, Key.Multiply, Key.Pound -> true
                                else -> false
                            }
                        }
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.key == Key.Call || event.key == Key.Multiply || event.key == Key.Pound) {
                            return@onPreviewKeyEvent true
                        }
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val digit = event.key.literalDigit()
                        if (digit != null) {
                            if (isInitialPress(event.nativeKeyEvent.repeatCount)) type(digit.toString())
                            return@onPreviewKeyEvent true
                        }
                        when (event.key) {
                            Key.DirectionDown -> {
                                saveFocus.requestFocus()
                                true
                            }
                            Key.DirectionCenter, Key.Enter -> {
                                if (isInitialPress(event.nativeKeyEvent.repeatCount)) submit()
                                true
                            }
                            else -> false
                        }
                    }
                    .testTag("edit-name-field"),
            )
            val error = localError ?: nameError
            val failureRes = failure?.toMessageRes()
            if (error != null || failureRes != null) {
                Text(
                    text = stringResource(failureRes ?: error?.toMessageRes() ?: R.string.error_generic),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp).testTag("edit-name-error"),
                )
            }
            Button(
                onClick = { submit() },
                enabled = !saving,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .focusRequester(saveFocus)
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            (event.key == Key.DirectionCenter || event.key == Key.Enter)
                        ) {
                            if (isInitialPress(event.nativeKeyEvent.repeatCount)) submit()
                            true
                        } else {
                            false
                        }
                    }
                    .testTag("edit-name-save"),
            ) {
                Text(stringResource(if (saving) R.string.home_loading else R.string.common_save))
            }
        }
        HintBar(
            hints = buildList {
                add(Hint("OK", stringResource(R.string.hint_save), onClick = ::submit))
                if (fieldFocused) {
                    add(Hint("▼", stringResource(R.string.hint_save), onClick = ::focusSave))
                    add(
                        Hint(
                            "Back",
                            stringResource(
                                if (value.text.isEmpty()) R.string.hint_close else R.string.hint_erase,
                            ),
                            onClick = ::backFromField,
                        ),
                    )
                }
            },
        )
    }
}

private fun NameError.toMessageRes(): Int = when (this) {
    NameError.Empty -> R.string.edit_name_invalid_empty
    NameError.PathSeparator -> R.string.edit_name_invalid_separator
    NameError.TooLong -> R.string.edit_name_invalid_too_long
    NameError.Reserved -> R.string.edit_name_invalid_reserved
    NameError.Unchanged -> R.string.edit_name_unchanged
}

private fun FileOpError.toMessageRes(): Int? = when (this) {
    FileOpError.EXISTS, FileOpError.UNCHANGED -> R.string.edit_name_exists
    FileOpError.NOT_WRITABLE -> R.string.operation_no_permission
    FileOpError.INVALID_NAME -> R.string.edit_name_invalid_empty
    FileOpError.INVALID_TARGET, FileOpError.NOT_FOUND -> R.string.details_not_found
    else -> null
}
