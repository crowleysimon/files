package com.crowleysimon.files.ui.nav

import com.crowleysimon.files.data.SelectionStore
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID

sealed interface Screen {
    data object Home : Screen
    data class Search(val scopePath: String?) : Screen
    data class Actions(
        val targetPath: String?,
        val isDirectory: Boolean,
        val isRoot: Boolean,
        val selection: List<String>,
        val picker: Boolean,
        val selectionId: String = "",
    ) : Screen
    data class Details(val path: String) : Screen
    data class EditName(val parentPath: String, val currentName: String?, val isDirectory: Boolean) : Screen
    data class Destination(
        val sources: List<String>,
        val move: Boolean,
        val startPath: String,
        val selectionId: String = "",
    ) : Screen
    data class Operation(val id: String) : Screen
    data class ConfirmDelete(val paths: List<String>, val selectionId: String = "") : Screen
    data object Settings : Screen
    data object Storage : Screen
}

/** Persist path arrays before navigation. SavedState contains only this miniature route. */
suspend fun Screen.withDurableSelection(store: SelectionStore): Screen {
    val paths = when (this) {
        is Screen.Actions -> selection
        is Screen.Destination -> sources
        is Screen.ConfirmDelete -> paths
        else -> emptyList()
    }
    val existing = when (this) {
        is Screen.Actions -> selectionId
        is Screen.Destination -> selectionId
        is Screen.ConfirmDelete -> selectionId
        else -> ""
    }
    if (paths.isEmpty() || existing.isNotEmpty()) return this
    val id = UUID.randomUUID().toString()
    store.write(id, paths)
    return when (this) {
        is Screen.Actions -> copy(selectionId = id)
        is Screen.Destination -> copy(selectionId = id)
        is Screen.ConfirmDelete -> copy(selectionId = id)
        else -> this
    }
}

private fun enc(value: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(StandardCharsets.UTF_8))
private fun dec(value: String): String? = runCatching {
    require(value.length <= 32 * 1024)
    String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)
}.getOrNull()
private fun bool(value: Boolean): String = if (value) "1" else "0"
private fun parseBool(value: String): Boolean? = when (value) { "1" -> true; "0" -> false; else -> null }
private fun id(value: String): String = if (value.isEmpty()) "" else {
    require(value.length <= 64 && value.matches(Regex("[A-Za-z0-9-]+")))
    value
}
private const val VERSION = "v2"

fun Screen.saveKey(): String = when (this) {
    Screen.Home -> "$VERSION:home"
    is Screen.Search -> "$VERSION:search:${scopePath?.let(::enc).orEmpty()}"
    is Screen.Actions -> "$VERSION:actions:${targetPath?.let(::enc).orEmpty()}:${bool(isDirectory)}:" +
        "${bool(isRoot)}:${id(selectionId)}:${bool(picker)}"
    is Screen.Details -> "$VERSION:details:${enc(path)}"
    is Screen.EditName -> "$VERSION:edit-name:${enc(parentPath)}:" +
        "${currentName?.let(::enc).orEmpty()}:${bool(isDirectory)}"
    is Screen.Destination -> "$VERSION:destination:${id(selectionId)}:${bool(move)}:${enc(startPath)}"
    is Screen.Operation -> "$VERSION:operation:${id(id)}"
    is Screen.ConfirmDelete -> "$VERSION:confirm-delete:${id(selectionId)}"
    Screen.Settings -> "$VERSION:settings"
    Screen.Storage -> "$VERSION:storage"
}

fun screenForKey(key: String): Screen? = runCatching {
    if (key.length > 64 * 1024) return null
    val parts = key.split(':')
    if (parts.firstOrNull() != VERSION || parts.size < 2) return null
    when (parts[1]) {
        "home" -> Screen.Home.takeIf { parts.size == 2 }
        "settings" -> Screen.Settings.takeIf { parts.size == 2 }
        "storage" -> Screen.Storage.takeIf { parts.size == 2 }
        "search" -> if (parts.size == 3) Screen.Search(dec(parts[2])?.ifEmpty { null }) else null
        "actions" -> if (parts.size == 7) Screen.Actions(
            dec(parts[2])?.ifEmpty { null }, parseBool(parts[3]) ?: return null,
            parseBool(parts[4]) ?: return null, emptyList(), parseBool(parts[6]) ?: return null, id(parts[5]),
        ) else null
        "details" -> if (parts.size == 3) dec(parts[2])?.takeIf(String::isNotEmpty)?.let(Screen::Details) else null
        "edit-name" -> if (parts.size == 5) Screen.EditName(
            dec(parts[2]) ?: return null, dec(parts[3])?.ifEmpty { null }, parseBool(parts[4]) ?: return null,
        ) else null
        "destination" -> if (parts.size == 5) Screen.Destination(
            emptyList(), parseBool(parts[3]) ?: return null, dec(parts[4]) ?: return null, id(parts[2]),
        ) else null
        "operation" -> if (parts.size == 3) id(parts[2]).takeIf(String::isNotEmpty)?.let(Screen::Operation) else null
        "confirm-delete" -> if (parts.size == 3) Screen.ConfirmDelete(emptyList(), id(parts[2])) else null
        else -> null
    }
}.getOrNull()
