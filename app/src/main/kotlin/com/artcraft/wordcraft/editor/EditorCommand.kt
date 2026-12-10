package com.artcraft.wordcraft.editor

import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.DocPosition
import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.HeaderFooterContent
import com.artcraft.wordcraft.model.HighlightColor
import com.artcraft.wordcraft.model.LineSpacing
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.SectionProps
import com.artcraft.wordcraft.model.VertAlign

sealed interface EditorCommand {
    data class UpdateParagraphText(
        val blockIndex: Int,
        val newText: String,
        val newCursorOffset: Int,
        val selectionEndOffset: Int = newCursorOffset
    ) : EditorCommand

    data class SplitParagraphAt(
        val blockIndex: Int,
        val offset: Int
    ) : EditorCommand

    data class MergeWithPreviousParagraph(
        val blockIndex: Int
    ) : EditorCommand

    data class ToggleBold(val selection: DocSelection) : EditorCommand
    data class ToggleItalic(val selection: DocSelection) : EditorCommand
    data class ToggleUnderline(val selection: DocSelection) : EditorCommand
    data class ToggleStrike(val selection: DocSelection) : EditorCommand

    data class ApplyCharProps(
        val selection: DocSelection,
        val transform: (CharProps) -> CharProps
    ) : EditorCommand

    data class SetTextColor(val selection: DocSelection, val colorRgb: Int?) : EditorCommand
    data class SetHighlight(val selection: DocSelection, val highlight: HighlightColor) : EditorCommand
    data class SetFontFamily(val selection: DocSelection, val font: String) : EditorCommand
    data class SetFontSize(val selection: DocSelection, val sizePt: Float) : EditorCommand
    data class SetVertAlign(val selection: DocSelection, val vertAlign: VertAlign) : EditorCommand
    data class ClearFormatting(val selection: DocSelection) : EditorCommand

    data class SetAlign(val blockIndex: Int, val align: Align) : EditorCommand
    data class SetParagraphStyle(val blockIndex: Int, val styleId: String) : EditorCommand
    data class UpdateParaProps(val blockIndex: Int, val transform: (ParaProps) -> ParaProps) : EditorCommand
    data class SetLineSpacing(val blockIndex: Int, val lineSpacing: LineSpacing) : EditorCommand
    data class ToggleBulletList(val blockIndex: Int) : EditorCommand
    data class ToggleNumberedList(val blockIndex: Int) : EditorCommand
    data class IndentParagraph(val blockIndex: Int, val delta: Int) : EditorCommand

    data class InsertHyperlink(
        val selection: DocSelection,
        val url: String,
        val displayText: String
    ) : EditorCommand

    data class InsertPageBreak(val afterBlockIndex: Int) : EditorCommand
    data class InsertHorizontalRule(val afterBlockIndex: Int) : EditorCommand

    data class InsertImage(
        val afterBlockIndex: Int,
        val mediaKey: String,
        val bytes: ByteArray,
        val widthPt: Float,
        val heightPt: Float,
        val altText: String = ""
    ) : EditorCommand

    data class UpdateImage(
        val blockIndex: Int,
        val widthPt: Float,
        val heightPt: Float,
        val altText: String,
        val align: Align
    ) : EditorCommand

    data class InsertTable(
        val afterBlockIndex: Int,
        val rows: Int,
        val cols: Int
    ) : EditorCommand

    data class UpdateTableCellText(
        val blockIndex: Int,
        val rowIndex: Int,
        val colIndex: Int,
        val newText: String
    ) : EditorCommand

    data class AddTableRow(val blockIndex: Int, val afterRowIndex: Int) : EditorCommand
    data class DeleteTableRow(val blockIndex: Int, val rowIndex: Int) : EditorCommand
    data class AddTableColumn(val blockIndex: Int, val afterColIndex: Int) : EditorCommand
    data class DeleteTableColumn(val blockIndex: Int, val colIndex: Int) : EditorCommand
    data class SetTableCellShading(
        val blockIndex: Int,
        val rowIndex: Int,
        val colIndex: Int,
        val shadingRgb: Int?
    ) : EditorCommand
    data class MergeCellRight(val blockIndex: Int, val rowIndex: Int, val colIndex: Int) : EditorCommand
    data class SetTableColumnWidth(val blockIndex: Int, val colIndex: Int, val widthPt: Float) : EditorCommand

    data class DeleteBlock(val blockIndex: Int) : EditorCommand
    data class DeleteRange(val selection: DocSelection) : EditorCommand

    data class UpdateSection(val section: SectionProps) : EditorCommand
    data class UpdateHeaderFooter(
        val header: HeaderFooterContent,
        val footer: HeaderFooterContent
    ) : EditorCommand

    data class ReplaceWholeDocument(val document: com.artcraft.wordcraft.model.Document, val cursor: DocPosition = DocPosition()) : EditorCommand
}
