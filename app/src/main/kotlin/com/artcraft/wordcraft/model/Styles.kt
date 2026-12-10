package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

enum class StyleKind(val ooxml: String) {
    PARAGRAPH("paragraph"),
    CHARACTER("character"),
    TABLE("table"),
    NUMBERING("numbering");

    companion object {
        fun fromOoxml(value: String?): StyleKind =
            entries.firstOrNull { it.ooxml.equals(value, ignoreCase = true) } ?: PARAGRAPH
    }
}

@Immutable
data class Style(
    val id: String,
    val name: String,
    val kind: StyleKind = StyleKind.PARAGRAPH,
    val basedOn: String? = null,
    val nextStyle: String? = null,
    val paraProps: ParaProps = ParaProps.EMPTY,
    val charProps: CharProps = CharProps.EMPTY,
    val isBuiltIn: Boolean = false
)

@Immutable
data class StyleSheet(
    val docDefaultPara: ParaProps = ParaProps(
        spaceAfterPt = 8f,
        lineSpacing = LineSpacing(1.15f, LineSpacingRule.AUTO)
    ),
    val docDefaultChar: CharProps = CharProps(
        font = "Calibri",
        sizePt = 11f,
        colorRgb = 0x1A1A1A
    ),
    val styles: Map<String, Style> = emptyMap()
) {
    fun get(id: String?): Style? = if (id == null) null else styles[id]

    fun paragraphStyles(): List<Style> =
        styles.values.filter { it.kind == StyleKind.PARAGRAPH }

    companion object {
        fun builtin(): StyleSheet {
            val list = listOf(
                Style(
                    id = "Normal",
                    name = "Normal",
                    kind = StyleKind.PARAGRAPH,
                    paraProps = ParaProps(spaceAfterPt = 8f, lineSpacing = LineSpacing(1.15f)),
                    charProps = CharProps(font = "Calibri", sizePt = 11f),
                    isBuiltIn = true
                ),
                Style(
                    id = "Title",
                    name = "Title",
                    kind = StyleKind.PARAGRAPH,
                    basedOn = "Normal",
                    nextStyle = "Normal",
                    paraProps = ParaProps(spaceBeforePt = 4f, spaceAfterPt = 6f, keepNext = true),
                    charProps = CharProps(sizePt = 26f, bold = true, colorRgb = 0x1E293B),
                    isBuiltIn = true
                ),
                Style(
                    id = "Subtitle",
                    name = "Subtitle",
                    kind = StyleKind.PARAGRAPH,
                    basedOn = "Normal",
                    nextStyle = "Normal",
                    paraProps = ParaProps(spaceAfterPt = 12f, keepNext = true),
                    charProps = CharProps(sizePt = 14f, italic = true, colorRgb = 0x475569),
                    isBuiltIn = true
                ),
                Style(
                    id = "Heading1",
                    name = "Heading 1",
                    kind = StyleKind.PARAGRAPH,
                    basedOn = "Normal",
                    nextStyle = "Normal",
                    paraProps = ParaProps(spaceBeforePt = 14f, spaceAfterPt = 4f, keepNext = true, outlineLevel = 0),
                    charProps = CharProps(sizePt = 18f, bold = true, colorRgb = 0x2B47B5),
                    isBuiltIn = true
                ),
                Style(
                    id = "Heading2",
                    name = "Heading 2",
                    kind = StyleKind.PARAGRAPH,
                    basedOn = "Normal",
                    nextStyle = "Normal",
                    paraProps = ParaProps(spaceBeforePt = 12f, spaceAfterPt = 4f, keepNext = true, outlineLevel = 1),
                    charProps = CharProps(sizePt = 15f, bold = true, colorRgb = 0x2B47B5),
                    isBuiltIn = true
                ),
                Style(
                    id = "Heading3",
                    name = "Heading 3",
                    kind = StyleKind.PARAGRAPH,
                    basedOn = "Normal",
                    nextStyle = "Normal",
                    paraProps = ParaProps(spaceBeforePt = 10f, spaceAfterPt = 2f, keepNext = true, outlineLevel = 2),
                    charProps = CharProps(sizePt = 13f, bold = true, colorRgb = 0x334155),
                    isBuiltIn = true
                ),
                Style(
                    id = "Quote",
                    name = "Quote",
                    kind = StyleKind.PARAGRAPH,
                    basedOn = "Normal",
                    nextStyle = "Normal",
                    paraProps = ParaProps(indentLeftPt = 24f, spaceBeforePt = 6f, spaceAfterPt = 8f),
                    charProps = CharProps(italic = true, colorRgb = 0x475569),
                    isBuiltIn = true
                ),
                Style(
                    id = "Code",
                    name = "Code",
                    kind = StyleKind.PARAGRAPH,
                    basedOn = "Normal",
                    nextStyle = "Normal",
                    paraProps = ParaProps(indentLeftPt = 12f, spaceBeforePt = 4f, spaceAfterPt = 6f, shadingRgb = 0xF1F5F9),
                    charProps = CharProps(font = "JetBrains Mono", sizePt = 10f),
                    isBuiltIn = true
                ),
                Style(
                    id = "ListParagraph",
                    name = "List Paragraph",
                    kind = StyleKind.PARAGRAPH,
                    basedOn = "Normal",
                    paraProps = ParaProps(indentLeftPt = 36f, spaceAfterPt = 4f),
                    isBuiltIn = true
                ),
                Style(
                    id = "Hyperlink",
                    name = "Hyperlink",
                    kind = StyleKind.CHARACTER,
                    charProps = CharProps(colorRgb = 0x1D4ED8, underline = Underline.SINGLE),
                    isBuiltIn = true
                )
            )
            return StyleSheet(styles = list.associateBy { it.id })
        }
    }
}
