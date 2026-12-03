package com.crowleysimon.files.domain

sealed interface NameError {
    data object Empty : NameError
    data object PathSeparator : NameError
    data object TooLong : NameError
    data object Reserved : NameError
    data object Unchanged : NameError
}

object NameRules {
    const val MAX_LENGTH = 255

    fun validate(name: String, originalName: String? = null): NameError? {
        if (name.isBlank()) return NameError.Empty
        if (name.any { it == '/' || it.code == 92 || it.code == 0 || it.isISOControl() }) {
            return NameError.PathSeparator
        }
        if (name == "." || name == "..") return NameError.Reserved
        if (name.length > MAX_LENGTH) return NameError.TooLong
        if (originalName != null && name == originalName) return NameError.Unchanged
        return null
    }
}
