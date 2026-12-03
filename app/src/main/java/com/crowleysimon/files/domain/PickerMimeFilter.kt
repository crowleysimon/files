package com.crowleysimon.files.domain

import java.util.Locale

object PickerMimeFilter {
    fun matches(mime: String?, requested: List<String>): Boolean {
        val wanted = requested
            .map { it.substringBefore(';').trim().lowercase(Locale.ROOT) }
            .filter(String::isNotEmpty)
            .map { if (it == "*") "*/*" else it }
        if (wanted.isEmpty() || wanted.any { it == "*/*" }) return true
        val actual = mime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        if (actual.isNullOrEmpty()) return false
        return wanted.any { request ->
            when {
                request.endsWith("/*") -> actual.startsWith(request.removeSuffix("*"))
                else -> actual == request
            }
        }
    }
}
