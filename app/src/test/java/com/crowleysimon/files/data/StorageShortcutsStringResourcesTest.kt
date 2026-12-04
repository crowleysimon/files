package com.crowleysimon.files.data

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageShortcutsStringResourcesTest {
    @Test
    fun shortcutLabelsAreDefinedAsStringResourcesNotHardcodedLiterals() {
        val root = File(System.getProperty("user.dir") ?: ".")
        val shortcutsSource = root.resolve("app/src/main/java/com/crowleysimon/files/data/StorageShortcuts.kt").readText()
        val strings = root.resolve("app/src/main/res/values/strings.xml").readText()

        val hardcodedLabels = listOf("\"Downloads\"", "\"Documents\"", "\"Pictures\"", "\"Music\"", "\"Movies\"")
        hardcodedLabels.forEach { literal ->
            assertFalse(
                "StorageShortcuts.kt must not hardcode user-facing label $literal; use a string resource",
                shortcutsSource.contains(literal),
            )
        }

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
