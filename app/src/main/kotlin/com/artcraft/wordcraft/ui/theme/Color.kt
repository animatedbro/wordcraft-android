package com.artcraft.wordcraft.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val BrandPrimary = Color(0xFF2B47B5)
val BrandOnPrimary = Color(0xFFFFFFFF)
val BrandPrimaryContainer = Color(0xFFDCE1FF)
val BrandOnPrimaryContainer = Color(0xFF001453)

val BrandSecondary = Color(0xFF595E72)
val BrandOnSecondary = Color(0xFFFFFFFF)
val BrandSecondaryContainer = Color(0xFFDEE2F9)
val BrandOnSecondaryContainer = Color(0xFF161B2C)

val BrandTertiary = Color(0xFF745470)
val BrandSurface = Color(0xFFFAF8FF)
val BrandSurfaceDark = Color(0xFF121318)

@Immutable
data class WordCraftExtendedColors(
    val paperSurface: Color,
    val paperOnSurface: Color,
    val paperBorder: Color,
    val printBackdrop: Color,
    val hyperlinkInk: Color,
    val searchMatchBackground: Color,
    val searchActiveMatchBackground: Color,
    val tableGridBorder: Color,
    val tableHeaderBackground: Color,
    val mutedInk: Color,
    val defaultTextSwatches: List<Color>,
    val defaultHighlightSwatches: List<Color>
)

val LightWordCraftExtendedColors = WordCraftExtendedColors(
    paperSurface = Color(0xFFFFFFFF),
    paperOnSurface = Color(0xFF1A1C1E),
    paperBorder = Color(0xFFDADCE0),
    printBackdrop = Color(0xFFE8EAED),
    hyperlinkInk = Color(0xFF1A56DB),
    searchMatchBackground = Color(0xFFFFF59D),
    searchActiveMatchBackground = Color(0xFFFFB74D),
    tableGridBorder = Color(0xFFBDC1C6),
    tableHeaderBackground = Color(0xFFF1F5F9),
    mutedInk = Color(0xFF64748B),
    defaultTextSwatches = listOf(
        Color(0xFF1A1C1E),
        Color(0xFF2B47B5),
        Color(0xFFB3261E),
        Color(0xFF146C2E),
        Color(0xFF7D5700),
        Color(0xFF6750A4)
    ),
    defaultHighlightSwatches = listOf(
        Color(0xFFFFF59D),
        Color(0xFFA5D6A7),
        Color(0xFF81D4FA),
        Color(0xFFF48FB1),
        Color(0xFFFFCC80)
    )
)

val DarkWordCraftExtendedColors = WordCraftExtendedColors(
    paperSurface = Color(0xFFFFFFFF),
    paperOnSurface = Color(0xFF1A1C1E),
    paperBorder = Color(0xFF5F6368),
    printBackdrop = Color(0xFF1E2025),
    hyperlinkInk = Color(0xFF8AB4F8),
    searchMatchBackground = Color(0xFF665C1E),
    searchActiveMatchBackground = Color(0xFF8C5319),
    tableGridBorder = Color(0xFF5F6368),
    tableHeaderBackground = Color(0xFF2A2D34),
    mutedInk = Color(0xFF9AA0A6),
    defaultTextSwatches = listOf(
        Color(0xFFE3E3E3),
        Color(0xFF8AB4F8),
        Color(0xFFF28B82),
        Color(0xFF81C995),
        Color(0xFFFDD663),
        Color(0xFFD0BCFF)
    ),
    defaultHighlightSwatches = listOf(
        Color(0xFFFFF59D),
        Color(0xFFA5D6A7),
        Color(0xFF81D4FA),
        Color(0xFFF48FB1),
        Color(0xFFFFCC80)
    )
)

fun Int.toComposeColor(): Color = Color(0xFF000000 or this.toLong())
