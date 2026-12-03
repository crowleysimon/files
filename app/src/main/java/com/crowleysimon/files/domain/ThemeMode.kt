package com.crowleysimon.files.domain

import com.crowleysimon.family.ui.prefs.FamilyThemeMode

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    fun next(): ThemeMode = when (this) {
        SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> SYSTEM
    }

    fun previous(): ThemeMode = when (this) {
        SYSTEM -> DARK
        DARK -> LIGHT
        LIGHT -> SYSTEM
    }

    fun toFamily(): FamilyThemeMode = when (this) {
        SYSTEM -> FamilyThemeMode.SYSTEM
        LIGHT -> FamilyThemeMode.LIGHT
        DARK -> FamilyThemeMode.DARK
    }
}

fun FamilyThemeMode.toLocal(): ThemeMode = when (this) {
    FamilyThemeMode.SYSTEM -> ThemeMode.SYSTEM
    FamilyThemeMode.LIGHT -> ThemeMode.LIGHT
    FamilyThemeMode.DARK -> ThemeMode.DARK
}
