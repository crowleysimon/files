package com.crowleysimon.files.domain

import com.crowleysimon.family.ui.components.FamilyHintBarStyle

enum class HintBarStyle {
    DEFAULT,
    COMPACT,
    OFF;

    fun next(): HintBarStyle = when (this) {
        DEFAULT -> COMPACT
        COMPACT -> OFF
        OFF -> DEFAULT
    }

    fun previous(): HintBarStyle = when (this) {
        DEFAULT -> OFF
        OFF -> COMPACT
        COMPACT -> DEFAULT
    }

    fun toFamily(): FamilyHintBarStyle = when (this) {
        DEFAULT -> FamilyHintBarStyle.DEFAULT
        COMPACT -> FamilyHintBarStyle.COMPACT
        OFF -> FamilyHintBarStyle.OFF
    }
}

fun FamilyHintBarStyle.toLocal(): HintBarStyle = when (this) {
    FamilyHintBarStyle.DEFAULT -> HintBarStyle.DEFAULT
    FamilyHintBarStyle.COMPACT -> HintBarStyle.COMPACT
    FamilyHintBarStyle.OFF -> HintBarStyle.OFF
}
