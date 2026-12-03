package com.crowleysimon.files.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.crowleysimon.family.ui.theme.FamilyAccent
import com.crowleysimon.family.ui.theme.FamilyTheme

val FilesAccent = FamilyAccent(
    lightPrimary = Color(0xFF455A6B),
    lightOnPrimary = Color(0xFFFFFFFF),
    lightPrimaryContainer = Color(0xFFDCE5ED),
    lightOnPrimaryContainer = Color(0xFF18242E),
    darkPrimary = Color(0xFFA7B7C8),
    darkOnPrimary = Color(0xFF101B24),
    darkPrimaryContainer = Color(0xFF233240),
    darkOnPrimaryContainer = Color(0xFFD5E1EC),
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
