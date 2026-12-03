package com.crowleysimon.files.ui.nav

import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * Every route in Files. The folder browser itself lives in HomeViewModel so the
 * Recent and Files tabs can keep independent place; these routes are the
 * modal/pushed surfaces around it.
 */
sealed interface Screen {
    data object Home : Screen
    data class Search(val scopePath: String?) : Screen
    data class Actions(
        val targetPath: String?,
        val isDirectory: Boolean,
        val isRoot: Boolean,
        val selection: List<String>,
        val picker: Boolean,
    ) : Screen
    data class Details(val path: String) : Screen
    data class EditName(
        val parentPath: String,
        val currentName: String?,
        val isDirectory: Boolean,
    ) : Screen
    data class Destination(
        val sources: List<String>,
        val move: Boolean,
        val startPath: String,
    ) : Screen
    data class Operation(
        val sources: List<String>,
        val destination: String,
        val move: Boolean,
    ) : Screen
    data class ConfirmDelete(val paths: List<String>) : Screen
    data object Settings : Screen
    data object Storage : Screen
}

private fun enc(value: String): String =
    Base64.getUrlEncoder().withoutPadding()
        .encodeToString(value.toByteArray(StandardCharsets.UTF_8))

private fun dec(value: String): String =
    String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)

private fun encPaths(paths: List<String>): String = paths.joinToString(",") { enc(it) }

private fun decPaths(value: String): List<String> =
    value.split(',').filter(String::isNotEmpty).map(::dec)

private fun bool(value: Boolean): String = if (value) "1" else "0"

private fun parseBool(value: String): Boolean = value == "1"

fun Screen.saveKey(): String = when (this) {
    Screen.Home -> "home"
    is Screen.Search -> "search:${scopePath?.let(::enc).orEmpty()}"
    is Screen.Actions -> "actions:${targetPath?.let(::enc).orEmpty()}:${bool(isDirectory)}:" +
        "${bool(isRoot)}:${encPaths(selection)}:${bool(picker)}"
    is Screen.Details -> "details:${enc(path)}"
    is Screen.EditName -> "edit-name:${enc(parentPath)}:" +
        "${currentName?.let(::enc).orEmpty()}:${bool(isDirectory)}"
    is Screen.Destination -> "destination:${encPaths(sources)}:${bool(move)}:${enc(startPath)}"
    is Screen.Operation -> "operation:${encPaths(sources)}:${enc(destination)}:${bool(move)}"
    is Screen.ConfirmDelete -> "confirm-delete:${encPaths(paths)}"
    Screen.Settings -> "settings"
    Screen.Storage -> "storage"
}

/**
 * Inverse of [saveKey] for [NavigatorSaver]. Null for keys that do not name a
 * screen, so a stale/newer saved stack can be dropped rather than crashing.
 */
fun screenForKey(key: String): Screen? = when {
    key == "home" -> Screen.Home
    key == "settings" -> Screen.Settings
    key == "storage" -> Screen.Storage
    key.startsWith("search:") -> {
        val rest = key.removePrefix("search:")
        Screen.Search(rest.takeIf(String::isNotEmpty)?.let(::dec))
    }
    key.startsWith("actions:") -> {
        val parts = key.removePrefix("actions:").split(':')
        if (parts.size != 5) return null
        Screen.Actions(
            targetPath = parts[0].takeIf(String::isNotEmpty)?.let(::dec),
            isDirectory = parseBool(parts[1]),
            isRoot = parseBool(parts[2]),
            selection = decPaths(parts[3]),
            picker = parseBool(parts[4]),
        )
    }
    key.startsWith("details:") ->
        key.removePrefix("details:").takeIf(String::isNotEmpty)?.let { Screen.Details(dec(it)) }
    key.startsWith("edit-name:") -> {
        val parts = key.removePrefix("edit-name:").split(':')
        if (parts.size != 3) return null
        Screen.EditName(
            parentPath = dec(parts[0]),
            currentName = parts[1].takeIf(String::isNotEmpty)?.let(::dec),
            isDirectory = parseBool(parts[2]),
        )
    }
    key.startsWith("destination:") -> {
        val parts = key.removePrefix("destination:").split(':')
        if (parts.size != 3) return null
        Screen.Destination(
            sources = decPaths(parts[0]),
            move = parseBool(parts[1]),
            startPath = dec(parts[2]),
        )
    }
    key.startsWith("operation:") -> {
        val parts = key.removePrefix("operation:").split(':')
        if (parts.size != 3) return null
        Screen.Operation(
            sources = decPaths(parts[0]),
            destination = dec(parts[1]),
            move = parseBool(parts[2]),
        )
    }
    key.startsWith("confirm-delete:") ->
        Screen.ConfirmDelete(decPaths(key.removePrefix("confirm-delete:")))
    else -> null
}
