package com.crowleysimon.files.ui.screens.actions

import com.crowleysimon.files.R

enum class ActionId {
    OPEN,
    OPEN_FOLDER,
    SHARE,
    RENAME,
    COPY,
    MOVE,
    DELETE,
    DETAILS,
    NEW_FOLDER,
    SELECT,
    SELECT_ALL,
    CLEAR_SELECTION,
    DONE,
    REFRESH,
    STORAGE,
    SETTINGS,
}

data class ActionItem(
    val id: ActionId,
    val labelRes: Int,
    val destructive: Boolean = false,
)

/**
 * The actions screen is deliberately a catalogue: nine numbered rows at most,
 * and picker contexts never expose mutating file-management actions.
 */
fun buildActions(
    targetPath: String?,
    isDirectory: Boolean,
    isRoot: Boolean,
    selection: List<String>,
    picker: Boolean,
): List<ActionItem> {
    if (picker) {
        if (selection.isNotEmpty()) {
            return buildList {
                add(ActionItem(ActionId.SELECT, R.string.action_select))
                if (selection.size == 1) add(ActionItem(ActionId.DETAILS, R.string.action_details))
                add(ActionItem(ActionId.SELECT_ALL, R.string.action_select_all))
                add(ActionItem(ActionId.CLEAR_SELECTION, R.string.action_clear_selection))
                add(ActionItem(ActionId.DONE, R.string.action_done))
            }
        }
        if (targetPath == null) return emptyList()
        return buildList {
            if (!isDirectory) add(ActionItem(ActionId.SELECT, R.string.action_select))
            if (isDirectory) add(ActionItem(ActionId.OPEN_FOLDER, R.string.action_open_folder))
            add(ActionItem(ActionId.DETAILS, R.string.action_details))
        }
    }

    if (selection.isNotEmpty()) {
        return buildList {
            add(ActionItem(ActionId.COPY, R.string.action_copy))
            add(ActionItem(ActionId.MOVE, R.string.action_move))
            add(ActionItem(ActionId.DELETE, R.string.action_delete, destructive = true))
            if (selection.size == 1) add(ActionItem(ActionId.DETAILS, R.string.action_details))
            add(ActionItem(ActionId.SELECT_ALL, R.string.action_select_all))
            add(ActionItem(ActionId.CLEAR_SELECTION, R.string.action_clear_selection))
            add(ActionItem(ActionId.DONE, R.string.action_done))
        }
    }

    if (targetPath == null) {
        return buildList {
            add(ActionItem(ActionId.REFRESH, R.string.action_refresh))
            add(ActionItem(ActionId.STORAGE, R.string.action_storage_info))
            add(ActionItem(ActionId.SETTINGS, R.string.action_settings))
        }.take(9)
    }

    if (isRoot) {
        return buildList {
            add(ActionItem(ActionId.OPEN_FOLDER, R.string.action_open_folder))
            add(ActionItem(ActionId.DETAILS, R.string.action_details))
            add(ActionItem(ActionId.REFRESH, R.string.action_refresh))
            add(ActionItem(ActionId.STORAGE, R.string.action_storage_info))
            add(ActionItem(ActionId.SETTINGS, R.string.action_settings))
        }
    }

    return buildList {
        add(
            ActionItem(
                if (isDirectory) ActionId.OPEN_FOLDER else ActionId.OPEN,
                if (isDirectory) R.string.action_open_folder else R.string.action_open,
            ),
        )
        if (!isDirectory) add(ActionItem(ActionId.SHARE, R.string.action_share))
        add(ActionItem(ActionId.RENAME, R.string.action_rename))
        add(ActionItem(ActionId.SELECT, R.string.action_select))
        add(ActionItem(ActionId.COPY, R.string.action_copy))
        add(ActionItem(ActionId.MOVE, R.string.action_move))
        add(ActionItem(ActionId.DELETE, R.string.action_delete, destructive = true))
        if (isDirectory && !isRoot) add(ActionItem(ActionId.NEW_FOLDER, R.string.action_new_folder))
        add(ActionItem(ActionId.DETAILS, R.string.action_details))
        add(ActionItem(ActionId.SETTINGS, R.string.action_settings))
    }.take(9)
}
