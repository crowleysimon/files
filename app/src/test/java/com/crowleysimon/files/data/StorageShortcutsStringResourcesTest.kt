package com.crowleysimon.files.data

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageShortcutsStringResourcesTest {
    @Test
    fun shortcutLabelsAreDefinedAsStringResourcesNotHardcodedLiterals() {
        // Gradle runs unit tests with the module directory as user.dir, but
        // some runners use the repository root. Support both.
        val workingDir = File(System.getProperty("user.dir") ?: ".")
        val appDir = if (workingDir.resolve("src/main").isDirectory) workingDir else workingDir.resolve("app")
        val shortcutsSource = appDir.resolve("src/main/java/com/crowleysimon/files/data/StorageShortcuts.kt").readText()
        val strings = appDir.resolve("src/main/res/values/strings.xml").readText()

        // Labels are the left-hand side of each `label to folder` pair. Folder
        // names on the right are filesystem paths, not user-facing labels.
        val hardcodedLabel = Regex("""^\s*"([^"]+)"\s+to\b""", RegexOption.MULTILINE)
            .find(shortcutsSource)
        assertFalse(
            "StorageShortcuts.kt must not hardcode user-facing label " +
                "\"${hardcodedLabel?.groupValues?.get(1)}\"; use a string resource",
            hardcodedLabel != null,
        )

        val requiredResources = listOf(
            "shortcut_downloads",
            "shortcut_documents",
            "shortcut_pictures",
            "shortcut_music",
            "shortcut_movies",
        )
        requiredResources.forEach { name ->
            assertTrue(
                "strings.xml must define string resource $name",
                strings.contains("name=\"$name\""),
            )
        }
    }
}
