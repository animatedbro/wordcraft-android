package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

enum class PageSizePreset(
    val displayName: String,
    val widthPt: Float,
    val heightPt: Float
) {
    LETTER("Letter (8.5 × 11 in)", 612f, 792f),
    A4("A4 (210 × 297 mm)", 595.28f, 841.89f),
    LEGAL("Legal (8.5 × 14 in)", 612f, 1008f),
    A5("A5 (148 × 210 mm)", 419.53f, 595.28f);

    companion object {
        fun matchSize(widthPt: Float, heightPt: Float): PageSizePreset {
            val w = minOf(widthPt, heightPt)
            val h = maxOf(widthPt, heightPt)
            return entries.minByOrNull { kotlin.math.abs(it.widthPt - w) + kotlin.math.abs(it.heightPt - h) }
                ?: LETTER
        }
    }
}

enum class PageOrientation {
    PORTRAIT,
    LANDSCAPE
}

@Immutable
data class PageMargins(
    val topPt: Float = 72f,
    val bottomPt: Float = 72f,
    val leftPt: Float = 72f,
    val rightPt: Float = 72f,
    val headerPt: Float = 36f,
    val footerPt: Float = 36f
)

@Immutable
data class HeaderFooterContent(
    val text: String = "",
    val align: Align = Align.CENTER,
    val showPageNumber: Boolean = false
) {
    fun isEmpty(): Boolean = text.isBlank() && !showPageNumber
}

@Immutable
data class SectionProps(
    val pageWidthPt: Float = PageSizePreset.LETTER.widthPt,
    val pageHeightPt: Float = PageSizePreset.LETTER.heightPt,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val margins: PageMargins = PageMargins(),
    val columns: Int = 1,
    val columnSpacePt: Float = 36f
) {
    val effectiveWidthPt: Float
        get() = if (orientation == PageOrientation.LANDSCAPE) maxOf(pageWidthPt, pageHeightPt)
        else minOf(pageWidthPt, pageHeightPt)

    val effectiveHeightPt: Float
        get() = if (orientation == PageOrientation.LANDSCAPE) minOf(pageWidthPt, pageHeightPt)
        else maxOf(pageWidthPt, pageHeightPt)

    val contentWidthPt: Float
        get() = (effectiveWidthPt - margins.leftPt - margins.rightPt).coerceAtLeast(100f)

    val contentHeightPt: Float
        get() = (effectiveHeightPt - margins.topPt - margins.bottomPt).coerceAtLeast(100f)
}
