package com.crowleysimon.files.ui.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crowleysimon.files.data.ListingError
import com.crowleysimon.files.data.display
import com.crowleysimon.files.domain.FileEntry
import com.crowleysimon.files.domain.Format
import com.crowleysimon.files.domain.MimeTypes
import com.crowleysimon.family.ui.components.DpadList
import com.crowleysimon.family.ui.components.EmptyState
import com.crowleysimon.family.ui.components.FocusableRow
import com.crowleysimon.family.ui.components.Hint
import com.crowleysimon.family.ui.components.HintBar
import com.crowleysimon.family.ui.components.ScreenHeader
import com.crowleysimon.family.ui.input.isInitialPress
import com.crowleysimon.family.ui.input.literalDigit
import java.time.Clock
import com.crowleysimon.files.R

@Composable
fun SearchScreen(
    query: String,
    results: List<FileEntry>,
    searching: Boolean,
    scopePath: String?,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpenResult: (FileEntry) -> Unit,
    onActions: (FileEntry) -> Unit,
    onBack: (() -> Unit)? = null,
    onFieldFocusChanged: (Boolean) -> Unit = {},
    singlePicker: Boolean = false,
    clock: Clock = Clock.systemDefaultZone(),
    error: ListingError? = null,
    truncated: Boolean = false,
) {
    val fieldFocus = remember { FocusRequester() }
    val resultsFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var resultsFocused by rememberSaveable { mutableStateOf(false) }
    var fieldFocused by remember { mutableStateOf(!resultsFocused) }
    var fieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(query, selection = TextRange(query.length)))
    }
    LaunchedEffect(query) {
        if (query != fieldValue.text) {
            fieldValue = TextFieldValue(query, selection = TextRange(query.length))
        }
    }

    LaunchedEffect(Unit) {
        if (resultsFocused) {
            resultsFocus.requestFocus()
        } else {
            fieldFocus.requestFocus()
        }
    }
    LaunchedEffect(results) {
        if (selected !in results.indices) selected = 0
    }

    fun insertDigit(digit: Char) {
        val start = fieldValue.selection.min
        val end = fieldValue.selection.max
        val text = digit.toString()
        fieldValue = fieldValue.copy(
            text = fieldValue.text.replaceRange(start, end, text),
            selection = TextRange(start + text.length),
        )
        onQueryChange(fieldValue.text)
    }

    fun submit() {
        keyboard?.hide()
        onSubmit()
    }

    fun submitAndFocusResults() {
        submit()
        resultsFocus.requestFocus()
    }

    fun erase() {
        val start = fieldValue.selection.min
        val end = fieldValue.selection.max
        val next = when {
            start != end -> fieldValue.text.removeRange(start, end)
            start > 0 -> fieldValue.text.removeRange(start - 1, start)
            else -> fieldValue.text
        }
        if (next != fieldValue.text) {
            val cursor = if (start != end) start else (start - 1).coerceAtLeast(0)
            fieldValue = TextFieldValue(next, selection = TextRange(cursor))
            onQueryChange(next)
        }
    }

    fun backFromField() {
        if (fieldValue.text.isNotEmpty()) {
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

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.title_search),
            subtitle = stringResource(
                if (scopePath == null) R.string.search_scope_all else R.string.search_scope_folder,
            ),
        )
        OutlinedTextField(
            value = fieldValue,
            onValueChange = {
                fieldValue = it
                onQueryChange(it.text)
            },
            singleLine = true,
            label = { Text(stringResource(R.string.search_field_prefix).trim()) },
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    submit()
                    resultsFocus.requestFocus()
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .focusRequester(fieldFocus)
                .onFocusChanged {
                    fieldFocused = it.isFocused
                    if (it.isFocused) resultsFocused = false
                    onFieldFocusChanged(it.isFocused)
                }
                // Call, *, and # are disabled in text fields (family guidelines
                // §1). The T9 IME's key filter commits printable keys before the
                // field's preview handler runs, so consume them on the pre-IME
                // path too; key-up must be swallowed as well so a filter cannot
                // commit the character on release. Digits need the same treatment:
                // T9 would otherwise commit the mapped letter ("8" -> "t") before
                // the preview handler can insert the literal digit, so insert it
                // here and consume the event before the IME sees it.
                .onPreInterceptKeyBeforeSoftKeyboard { event ->
                    val digit = event.key.literalDigit()
                    if (digit != null) {
                        if (event.type == KeyEventType.KeyDown &&
                            isInitialPress(event.nativeKeyEvent.repeatCount)
                        ) {
                            insertDigit(digit)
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
                        if (isInitialPress(event.nativeKeyEvent.repeatCount)) {
                            insertDigit(digit)
                        }
                        return@onPreviewKeyEvent true
                    }
                    when (event.key) {
                        Key.DirectionDown -> {
                            submit()
                            resultsFocus.requestFocus()
                            true
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            if (isInitialPress(event.nativeKeyEvent.repeatCount)) {
                                submit()
                                resultsFocus.requestFocus()
                            }
                            true
                        }
                        else -> false
                    }
                }
                .testTag("search-field"),
        )
        if (searching) {
            Text(
                text = stringResource(R.string.home_loading),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        if (truncated) {
            Text(
                text = stringResource(R.string.search_truncated),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (error != null) {
                Text(
                    text = error.display(LocalContext.current),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp),
                )
            } else {
                if (!searching && results.isEmpty()) {
                    EmptyState(
                        title = stringResource(
                            if (query.isBlank()) R.string.search_start else R.string.search_empty,
                        ),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                DpadList(
                items = results,
                keyOf = { it.path },
                selectedIndex = selected,
                onSelectedIndexChange = { selected = it },
                onConfirm = onOpenResult,
                focusRequester = resultsFocus,
                autoFocus = false,
                selectionVisible = results.isNotEmpty(),
                onVerticalMove = { index, down ->
                    if (!down && index == 0) {
                        fieldFocus.requestFocus()
                        true
                    } else {
                        false
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .onFocusChanged {
                        if (it.isFocused) {
                            resultsFocused = true
                            onFieldFocusChanged(false)
                        }
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val item = results.getOrNull(selected)
                        when (event.key) {
                            Key.Call -> {
                                if (isInitialPress(event.nativeKeyEvent.repeatCount) && item != null) {
                                    onOpenResult(item)
                                }
                                true
                            }
                            Key.Multiply -> {
                                if (isInitialPress(event.nativeKeyEvent.repeatCount) && item != null) {
                                    onActions(item)
                                }
                                true
                            }
                            else -> false
                        }
                    }
                    .testTag("search-results"),
                row = { entry, focused ->
                    FocusableRow(focused = focused, onClick = { onOpenResult(entry) }) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${Format.displayPath(entry.parentPath)} · ${Format.bytes(entry.size)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
        }
        val selectedResult = results.getOrNull(selected)
        HintBar(
            hints = buildList {
                if (fieldFocused) {
                    add(Hint("OK", stringResource(R.string.hint_search), onClick = ::submitAndFocusResults))
                    add(Hint("▼", stringResource(R.string.hint_results), onClick = ::submitAndFocusResults))
                    add(
                        Hint(
                            "Back",
                            stringResource(
                                if (fieldValue.text.isEmpty()) R.string.hint_close else R.string.hint_erase,
                            ),
                            onClick = ::backFromField,
                        ),
                    )
                } else {
                    if (selectedResult != null) {
                        add(
                            Hint(
                                "✱",
                                stringResource(
                                    if (singlePicker) R.string.hint_details else R.string.hint_actions,
                                ),
                                onClick = { onActions(selectedResult) },
                            ),
                        )
                    }
                    add(
                        Hint(
                            "▲",
                            stringResource(R.string.hint_search),
                            onClick = { fieldFocus.requestFocus() },
                        ),
                    )
                }
            },
        )
    }
}
