package com.crowleysimon.files.domain

import android.content.Intent

/** The caller's request, read once from the launching intent. */
data class PickerRequest(
    val isPicker: Boolean = false,
    val mimeTypes: List<String> = listOf("*/*"),
    val allowMultiple: Boolean = false,
    val title: String? = null,
) {
    companion object {
        fun fromIntent(intent: Intent?): PickerRequest? {
            val action = intent?.action ?: return null
            if (action != Intent.ACTION_OPEN_DOCUMENT && action != Intent.ACTION_GET_CONTENT) {
                return null
            }
            val explicit = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
                ?.map(String::trim)
                ?.filter(String::isNotEmpty)
                .orEmpty()
            val type = intent.type?.takeIf { it.isNotBlank() }
            return PickerRequest(
                isPicker = true,
                mimeTypes = when {
                    explicit.isNotEmpty() -> explicit
                    type != null -> listOf(type)
                    else -> listOf("*/*")
                },
                allowMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false),
                title = intent.getStringExtra(Intent.EXTRA_TITLE),
            )
        }
    }
}
