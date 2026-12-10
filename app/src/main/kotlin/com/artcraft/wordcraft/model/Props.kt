package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

enum class Underline(val ooxml: String) {
    NONE("none"),
    SINGLE("single"),
    DOUBLE("double"),
    DOTTED("dotted"),
    DASH("dash"),
    WAVE("wave");

    companion object {
        fun fromOoxml(value: String?): Underline =
            entries.firstOrNull { it.ooxml.equals(value, ignoreCase = true) }
                ?: if (value.isNullOrBlank() || value == "none") NONE else SINGLE
    }
}

enum class VertAlign(val ooxml: String) {
    BASELINE("baseline"),
    SUPERSCRIPT("superscript"),
    SUBSCRIPT("subscript");

    companion object {
        fun fromOoxml(value: String?): VertAlign =
            entries.firstOrNull { it.ooxml.equals(value, ignoreCase = true) } ?: BASELINE
    }
}

enum class HighlightColor(val ooxml: String, val argb: Long) {
    NONE("none", 0x00000000L),
    YELLOW("yellow", 0xFFFFFF00L),
    GREEN("green", 0xFF00FF00L),
    CYAN("cyan", 0xFF00FFFFL),
    MAGENTA("magenta", 0xFFFF00FFL),
    BLUE("blue", 0xFF0000FFL),
    RED("red", 0xFFFF0000L),
    DARK_BLUE("darkBlue", 0xFF000080L),
    DARK_CYAN("darkCyan", 0xFF008080L),
    DARK_GREEN("darkGreen", 0xFF008000L),
    DARK_MAGENTA("darkMagenta", 0xFF800080L),
    DARK_RED("darkRed", 0xFF800000L),
    DARK_YELLOW("darkYellow", 0xFF808000L),
    DARK_GRAY("darkGray", 0xFF808080L),
    LIGHT_GRAY("lightGray", 0xFFC0C0C0L);

    companion object {
        fun fromOoxml(value: String?): HighlightColor =
            entries.firstOrNull { it.ooxml.equals(value, ignoreCase = true) } ?: NONE
    }
}

object TextColorPalette {
    val presets: List<Pair<String, Long>> = listOf(
        "Auto" to 0xFF000000L,
        "Dark Gray" to 0xFF424242L,
        "Slate" to 0xFF546E7AL,
        "Royal Blue" to 0xFF2B47B5L,
        "Teal" to 0xFF00796BL,
        "Forest" to 0xFF2E7D32L,
        "Crimson" to 0xFFC62828L,
        "Amber" to 0xFFEF6C00L,
        "Purple" to 0xFF6A1B9AL
    )
}

@Immutable
data class CharProps(
    val styleId: String? = null,
    val font: String? = null,
    val sizePt: Float? = null,
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val underline: Underline? = null,
    val strike: Boolean? = null,
    val colorRgb: Int? = null,
    val highlight: HighlightColor? = null,
    val vertAlign: VertAlign? = null,
    val allCaps: Boolean? = null,
    val smallCaps: Boolean? = null,
    val shadingRgb: Int? = null
) {
    fun isEmpty(): Boolean =
        styleId == null && font == null && sizePt == null && bold == null &&
            italic == null && underline == null && strike == null && colorRgb == null &&
            highlight == null && vertAlign == null && allCaps == null &&
            smallCaps == null && shadingRgb == null

    fun mergeOver(base: CharProps): CharProps = CharProps(
        styleId = styleId ?: base.styleId,
        font = font ?: base.font,
        sizePt = sizePt ?: base.sizePt,
        bold = bold ?: base.bold,
        italic = italic ?: base.italic,
        underline = underline ?: base.underline,
        strike = strike ?: base.strike,
        colorRgb = colorRgb ?: base.colorRgb,
        highlight = highlight ?: base.highlight,
        vertAlign = vertAlign ?: base.vertAlign,
        allCaps = allCaps ?: base.allCaps,
        smallCaps = smallCaps ?: base.smallCaps,
        shadingRgb = shadingRgb ?: base.shadingRgb
    )

    companion object {
        val EMPTY = CharProps()
    }
}

enum class Align(val ooxml: String) {
    LEFT("left"),
    CENTER("center"),
    RIGHT("right"),
    JUSTIFY("both");

    companion object {
        fun fromOoxml(value: String?): Align = when (value?.lowercase()) {
            "center" -> CENTER
            "right", "end" -> RIGHT
            "both", "justify", "distribute" -> JUSTIFY
            else -> LEFT
        }
    }
}

enum class LineSpacingRule(val ooxml: String) {
    AUTO("auto"),
    AT_LEAST("atLeast"),
    EXACT("exact");

    companion object {
        fun fromOoxml(value: String?): LineSpacingRule =
            entries.firstOrNull { it.ooxml.equals(value, ignoreCase = true) } ?: AUTO
    }
}

@Immutable
data class LineSpacing(
    val value: Float = 1.15f,
    val rule: LineSpacingRule = LineSpacingRule.AUTO
)

@Immutable
data class NumRef(
    val numId: Int,
    val level: Int = 0
)

@Immutable
data class BorderSpec(
    val style: String = "single",
    val sizeEighthsPt: Int = 4,
    val colorRgb: Int = 0x000000
)

@Immutable
data class Borders(
    val top: BorderSpec? = null,
    val bottom: BorderSpec? = null,
    val left: BorderSpec? = null,
    val right: BorderSpec? = null
) {
    fun isEmpty(): Boolean = top == null && bottom == null && left == null && right == null
}

enum class TabAlign(val ooxml: String) {
    LEFT("left"),
    CENTER("center"),
    RIGHT("right"),
    DECIMAL("decimal"),
    CLEAR("clear");

    companion object {
        fun fromOoxml(value: String?): TabAlign =
            entries.firstOrNull { it.ooxml.equals(value, ignoreCase = true) } ?: LEFT
    }
}

@Immutable
data class TabStop(
    val positionPt: Float,
    val align: TabAlign = TabAlign.LEFT,
    val leader: String? = null
)

@Immutable
data class ParaProps(
    val styleId: String? = null,
    val align: Align? = null,
    val indentLeftPt: Float? = null,
    val indentRightPt: Float? = null,
    val indentFirstPt: Float? = null,
    val spaceBeforePt: Float? = null,
    val spaceAfterPt: Float? = null,
    val lineSpacing: LineSpacing? = null,
    val keepNext: Boolean? = null,
    val keepLines: Boolean? = null,
    val pageBreakBefore: Boolean? = null,
    val outlineLevel: Int? = null,
    val numbering: NumRef? = null,
    val shadingRgb: Int? = null,
    val borders: Borders? = null,
    val tabs: List<TabStop>? = null,
    val rtl: Boolean? = null
) {
    fun isEmpty(): Boolean =
        styleId == null && align == null && indentLeftPt == null && indentRightPt == null &&
            indentFirstPt == null && spaceBeforePt == null && spaceAfterPt == null &&
            lineSpacing == null && keepNext == null && keepLines == null &&
            pageBreakBefore == null && outlineLevel == null && numbering == null &&
            shadingRgb == null && borders == null && tabs == null && rtl == null

    fun mergeOver(base: ParaProps): ParaProps = ParaProps(
        styleId = styleId ?: base.styleId,
        align = align ?: base.align,
        indentLeftPt = indentLeftPt ?: base.indentLeftPt,
        indentRightPt = indentRightPt ?: base.indentRightPt,
        indentFirstPt = indentFirstPt ?: base.indentFirstPt,
        spaceBeforePt = spaceBeforePt ?: base.spaceBeforePt,
        spaceAfterPt = spaceAfterPt ?: base.spaceAfterPt,
        lineSpacing = lineSpacing ?: base.lineSpacing,
        keepNext = keepNext ?: base.keepNext,
        keepLines = keepLines ?: base.keepLines,
        pageBreakBefore = pageBreakBefore ?: base.pageBreakBefore,
        outlineLevel = outlineLevel ?: base.outlineLevel,
        numbering = numbering ?: base.numbering,
        shadingRgb = shadingRgb ?: base.shadingRgb,
        borders = borders ?: base.borders,
        tabs = tabs ?: base.tabs,
        rtl = rtl ?: base.rtl
    )

    companion object {
        val EMPTY = ParaProps()
    }
}
