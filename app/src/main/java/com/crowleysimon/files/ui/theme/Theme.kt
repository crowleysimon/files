package com.crowleysimon.files.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.crowleysimon.family.ui.theme.FamilyAccent
import com.crowleysimon.family.ui.theme.FamilyTheme

val FilesAccent = FamilyAccent(
    lightPrimary = Color(0xFF33547D),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFEAEFF6),
    lightOnPrimaryContainer = Color(0xFF10223A),
    darkPrimary = Color(0xFF86B0E0),
    darkOnPrimary = Color(0xFF081321),
    darkPrimaryContainer = Color(0xFF142030),
    darkOnPrimaryContainer = Color(0xFFD6E5F7),
)

@Composable
fun FilesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    FamilyTheme(
        accent = FilesAccent,
        darkTheme = darkTheme,
        content = content,
    )
}
