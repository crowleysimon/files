package com.crowleysimon.files.provider

import java.nio.charset.StandardCharsets
import java.util.Base64

/** Opaque document IDs keep paths out of URLs while staying stable for callers. */
object DocumentIds {
    fun encode(path: String): String =
        Base64.getUrlEncoder().withoutPadding()
            .encodeToString(path.toByteArray(StandardCharsets.UTF_8))

    fun decode(id: String): String? {
        if (id.isEmpty()) return null
        val path = try {
            String(Base64.getUrlDecoder().decode(id), StandardCharsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (!path.startsWith("/") || path == "/" || path.any { it.code == 0 }) return null
        return path
    }
}
