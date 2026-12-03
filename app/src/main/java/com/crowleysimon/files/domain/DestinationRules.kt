package com.crowleysimon.files.domain

import java.io.File

object DestinationRules {
    /** A destination is refused when it is one of the sources or inside one. */
    fun isInsideSource(sourcePath: String, destinationPath: String): Boolean {
        val source = File(sourcePath).canonicalPath
        val destination = File(destinationPath).canonicalPath
        return destination == source || destination.startsWith(source + File.separator)
    }

    fun refuses(sources: List<String>, destinationPath: String): Boolean =
        sources.any { isInsideSource(it, destinationPath) }
}
