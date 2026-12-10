package com.artcraft.wordcraft.editor

import com.artcraft.wordcraft.docx.StyleResolver
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.DocPosition
import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.NumRef
import com.artcraft.wordcraft.model.Numbering
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.Paragraph
import com.artcraft.wordcraft.model.RowProps
import com.artcraft.wordcraft.model.Table
import com.artcraft.wordcraft.model.TableCell
import com.artcraft.wordcraft.model.TableRow
import com.artcraft.wordcraft.model.TextRun
import com.artcraft.wordcraft.model.Underline
import com.artcraft.wordcraft.model.newBlockId

class EditorState(
    initialDocument: Document = Document(),
    initialSelection: DocSelection = DocSelection()
) {
    var document: Document = initialDocument.ensureNonEmpty()
        private set

    var selection: DocSelection = initialSelection
        private set

    var pendingCharProps: CharProps? = null
        private set

    private val undoManager = UndoManager()

    val canUndo: Boolean get() = undoManager.canUndo
    val canRedo: Boolean get() = undoManager.canRedo

    fun updateSelection(newSelection: DocSelection) {
        selection = newSelection
        pendingCharProps = null
    }

    fun currentResolvedCharProps(): CharProps {
        val pending = pendingCharProps
        if (pending != null) return pending
        val pos = selection.start
        val block = document.body.getOrNull(pos.blockIndex) as? Block.ParagraphBlock
            ?: return StyleResolver.resolveCharProps(CharProps.EMPTY, "Normal", document.styles)
        val direct = block.paragraph.charPropsAt(pos.offset)
        return StyleResolver.resolveCharProps(direct, block.paragraph.props.styleId, document.styles)
    }

    fun currentResolvedParaProps(): ParaProps {
        val pos = selection.start
        val block = document.body.getOrNull(pos.blockIndex) as? Block.ParagraphBlock
            ?: return StyleResolver.resolveParagraphProps(ParaProps.EMPTY, document.styles)
        return StyleResolver.resolveParagraphProps(block.paragraph.props, document.styles)
    }

    fun undo(): Boolean {
        val snap = undoManager.undo(document, selection) ?: return false
        document = snap.document
        selection = snap.selection
        pendingCharProps = null
        return true
    }

    fun redo(): Boolean {
        val snap = undoManager.redo(document, selection) ?: return false
        document = snap.document
        selection = snap.selection
        pendingCharProps = null
        return true
    }

    fun resetHistory() {
        undoManager.clear()
    }

    fun execute(command: EditorCommand): Boolean {
        val prevDoc = document
        val prevSel = selection
        val isTyping = command is EditorCommand.UpdateParagraphText

        val changed = when (command) {
            is EditorCommand.UpdateParagraphText -> handleUpdateParagraphText(command)
            is EditorCommand.SplitParagraphAt -> handleSplitParagraph(command)
            is EditorCommand.MergeWithPreviousParagraph -> handleMergeWithPrevious(command)
            is EditorCommand.ToggleBold -> applyCharToggle(command.selection) { cur ->
                cur.copy(bold = !(cur.bold ?: false))
            }
            is EditorCommand.ToggleItalic -> applyCharToggle(command.selection) { cur ->
                cur.copy(italic = !(cur.italic ?: false))
            }
            is EditorCommand.ToggleUnderline -> applyCharToggle(command.selection) { cur ->
                val next = if (cur.underline == null || cur.underline == Underline.NONE) Underline.SINGLE else Underline.NONE
                cur.copy(underline = next)
            }
            is EditorCommand.ToggleStrike -> applyCharToggle(command.selection) { cur ->
                cur.copy(strike = !(cur.strike ?: false))
            }
            is EditorCommand.ApplyCharProps -> applyCharToggle(command.selection, command.transform)
            is EditorCommand.SetTextColor -> applyCharToggle(command.selection) { it.copy(colorRgb = command.colorRgb) }
            is EditorCommand.SetHighlight -> applyCharToggle(command.selection) { it.copy(highlight = command.highlight) }
            is EditorCommand.SetFontFamily -> applyCharToggle(command.selection) { it.copy(font = command.font) }
            is EditorCommand.SetFontSize -> applyCharToggle(command.selection) { it.copy(sizePt = command.sizePt) }
            is EditorCommand.SetVertAlign -> applyCharToggle(command.selection) { it.copy(vertAlign = command.vertAlign) }
            is EditorCommand.ClearFormatting -> applyCharToggle(command.selection) { CharProps.EMPTY }
            is EditorCommand.SetAlign -> updateParaProps(command.blockIndex) { it.copy(align = command.align) }
            is EditorCommand.SetParagraphStyle -> handleSetStyle(command.blockIndex, command.styleId)
            is EditorCommand.UpdateParaProps -> updateParaProps(command.blockIndex, command.transform)
            is EditorCommand.SetLineSpacing -> updateParaProps(command.blockIndex) { it.copy(lineSpacing = command.lineSpacing) }
            is EditorCommand.ToggleBulletList -> toggleList(command.blockIndex, Numbering.BULLET_NUM_ID)
            is EditorCommand.ToggleNumberedList -> toggleList(command.blockIndex, Numbering.DECIMAL_NUM_ID)
            is EditorCommand.IndentParagraph -> handleIndent(command.blockIndex, command.delta)
            is EditorCommand.InsertHyperlink -> handleInsertHyperlink(command)
            is EditorCommand.InsertPageBreak -> insertBlockAfter(command.afterBlockIndex, Block.PageBreakBlock())
            is EditorCommand.InsertHorizontalRule -> insertBlockAfter(command.afterBlockIndex, Block.HorizontalRuleBlock())
            is EditorCommand.InsertImage -> handleInsertImage(command)
            is EditorCommand.UpdateImage -> handleUpdateImage(command)
            is EditorCommand.InsertTable -> handleInsertTable(command)
            is EditorCommand.UpdateTableCellText -> handleUpdateTableCellText(command)
            is EditorCommand.AddTableRow -> handleAddTableRow(command)
            is EditorCommand.DeleteTableRow -> handleDeleteTableRow(command)
            is EditorCommand.AddTableColumn -> handleAddTableColumn(command)
            is EditorCommand.DeleteTableColumn -> handleDeleteTableColumn(command)
            is EditorCommand.SetTableCellShading -> handleSetCellShading(command)
            is EditorCommand.MergeCellRight -> handleMergeCellRight(command)
            is EditorCommand.SetTableColumnWidth -> handleSetColWidth(command)
            is EditorCommand.DeleteBlock -> handleDeleteBlock(command.blockIndex)
            is EditorCommand.DeleteRange -> handleDeleteRange(command.selection)
            is EditorCommand.UpdateSection -> {
                document = document.copy(section = command.section)
                true
            }
            is EditorCommand.UpdateHeaderFooter -> {
                document = document.copy(header = command.header, footer = command.footer)
                true
            }
            is EditorCommand.ReplaceWholeDocument -> {
                document = command.document.ensureNonEmpty()
                selection = DocSelection(command.cursor, command.cursor)
                true
            }
        }

        if (changed && document != prevDoc) {
            undoManager.record(prevDoc, prevSel, isTyping = isTyping)
        }
        return changed
    }

    private fun handleUpdateParagraphText(cmd: EditorCommand.UpdateParagraphText): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.ParagraphBlock ?: return false
        val updatedPara = block.paragraph.withReplacedText(cmd.newText)
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(paragraph = updatedPara)
        document = document.copy(body = body)
        val clampedStart = cmd.newCursorOffset.coerceIn(0, updatedPara.length)
        val clampedEnd = cmd.selectionEndOffset.coerceIn(0, updatedPara.length)
        selection = DocSelection(
            DocPosition(cmd.blockIndex, clampedStart),
            DocPosition(cmd.blockIndex, clampedEnd)
        )
        return true
    }

    private fun handleSplitParagraph(cmd: EditorCommand.SplitParagraphAt): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.ParagraphBlock ?: return false
        val p = block.paragraph

        // Pressing Enter on an empty list item exits the list
        if (p.props.numbering != null && p.plainText().isEmpty()) {
            return updateParaProps(cmd.blockIndex) { it.copy(numbering = null, indentLeftPt = null) }
        }

        val splitOffset = cmd.offset.coerceIn(0, p.length)
        val leftRuns = p.slice(0, splitOffset).ifEmpty { listOf(TextRun("", p.markProps)) }
        val rightRuns = p.slice(splitOffset, p.length).ifEmpty { listOf(TextRun("", p.charPropsAt(splitOffset))) }

        val nextStyleId = p.props.styleId?.let { document.styles.get(it)?.nextStyle } ?: p.props.styleId
        val nextParaProps = if (p.props.numbering != null) {
            p.props
        } else {
            p.props.copy(styleId = nextStyleId)
        }

        val leftBlock = block.copy(paragraph = p.copy(runs = leftRuns).normalized())
        val rightBlock = Block.ParagraphBlock(
            paragraph = Paragraph(runs = rightRuns, props = nextParaProps, markProps = p.markProps).normalized()
        )

        val body = document.body.toMutableList()
        body[cmd.blockIndex] = leftBlock
        body.add(cmd.blockIndex + 1, rightBlock)
        document = document.copy(body = body)
        val newPos = DocPosition(cmd.blockIndex + 1, 0)
        selection = DocSelection(newPos, newPos)
        return true
    }

    private fun handleMergeWithPrevious(cmd: EditorCommand.MergeWithPreviousParagraph): Boolean {
        if (cmd.blockIndex <= 0) return false
        val current = document.body.getOrNull(cmd.blockIndex) as? Block.ParagraphBlock ?: return false
        if (current.paragraph.props.numbering != null) {
            // Backspace at start of list item removes list formatting first
            return updateParaProps(cmd.blockIndex) { it.copy(numbering = null, indentLeftPt = null) }
        }
        val prevIndex = cmd.blockIndex - 1
        val prev = document.body.getOrNull(prevIndex) as? Block.ParagraphBlock ?: return false
        val joinOffset = prev.paragraph.length
        val mergedRuns = (prev.paragraph.runs + current.paragraph.runs).filter { it.text.isNotEmpty() }
            .ifEmpty { listOf(TextRun("", prev.paragraph.markProps)) }
        val mergedPara = prev.paragraph.copy(runs = mergedRuns).normalized()

        val body = document.body.toMutableList()
        body[prevIndex] = prev.copy(paragraph = mergedPara)
        body.removeAt(cmd.blockIndex)
        document = document.copy(body = body).ensureNonEmpty()
        val pos = DocPosition(prevIndex, joinOffset)
        selection = DocSelection(pos, pos)
        return true
    }

    private fun applyCharToggle(sel: DocSelection, transform: (CharProps) -> CharProps): Boolean {
        if (sel.isCollapsed) {
            val resolved = currentResolvedCharProps()
            val next = transform(resolved)
            pendingCharProps = next
            val block = document.body.getOrNull(sel.start.blockIndex) as? Block.ParagraphBlock ?: return true
            if (block.paragraph.length == 0) {
                val body = document.body.toMutableList()
                body[sel.start.blockIndex] = block.copy(
                    paragraph = block.paragraph.copy(runs = listOf(TextRun("", next)), markProps = next)
                )
                document = document.copy(body = body)
            }
            return true
        }

        val start = sel.start
        val end = sel.end
        val body = document.body.toMutableList()
        var modified = false

        for (idx in start.blockIndex..end.blockIndex.coerceAtMost(body.lastIndex)) {
            val block = body[idx] as? Block.ParagraphBlock ?: continue
            val p = block.paragraph
            val localStart = if (idx == start.blockIndex) start.offset.coerceIn(0, p.length) else 0
            val localEnd = if (idx == end.blockIndex) end.offset.coerceIn(0, p.length) else p.length
            if (localEnd <= localStart && p.length > 0) continue

            val newRuns = mutableListOf<TextRun>()
            newRuns.addAll(p.slice(0, localStart))
            val middle = p.slice(localStart, localEnd)
            for (run in middle) {
                val base = StyleResolver.resolveCharProps(run.props, p.props.styleId, document.styles)
                newRuns.add(run.copy(props = transform(base)))
            }
            newRuns.addAll(p.slice(localEnd, p.length))
            body[idx] = block.copy(paragraph = p.copy(runs = newRuns).normalized())
            modified = true
        }
        if (modified) {
            document = document.copy(body = body)
        }
        return modified
    }

    private fun updateParaProps(blockIndex: Int, transform: (ParaProps) -> ParaProps): Boolean {
        val block = document.body.getOrNull(blockIndex) as? Block.ParagraphBlock ?: return false
        val updated = block.paragraph.copy(props = transform(block.paragraph.props))
        val body = document.body.toMutableList()
        body[blockIndex] = block.copy(paragraph = updated)
        document = document.copy(body = body)
        return true
    }

    private fun handleSetStyle(blockIndex: Int, styleId: String): Boolean {
        val block = document.body.getOrNull(blockIndex) as? Block.ParagraphBlock ?: return false
        val body = document.body.toMutableList()
        body[blockIndex] = block.copy(
            paragraph = block.paragraph.copy(props = block.paragraph.props.copy(styleId = styleId))
        )
        document = document.copy(body = body)
        return true
    }

    private fun toggleList(blockIndex: Int, numId: Int): Boolean {
        return updateParaProps(blockIndex) { props ->
            if (props.numbering?.numId == numId) {
                props.copy(numbering = null, indentLeftPt = null)
            } else {
                props.copy(numbering = NumRef(numId, props.numbering?.level ?: 0), indentLeftPt = 36f)
            }
        }
    }

    private fun handleIndent(blockIndex: Int, delta: Int): Boolean {
        return updateParaProps(blockIndex) { props ->
            val num = props.numbering
            if (num != null) {
                val nextLvl = (num.level + delta).coerceIn(0, 8)
                props.copy(numbering = num.copy(level = nextLvl), indentLeftPt = 36f * (nextLvl + 1))
            } else {
                val cur = props.indentLeftPt ?: 0f
                val next = (cur + delta * 18f).coerceIn(0f, 216f)
                props.copy(indentLeftPt = if (next == 0f) null else next)
            }
        }
    }

    private fun handleInsertHyperlink(cmd: EditorCommand.InsertHyperlink): Boolean {
        val idx = cmd.selection.start.blockIndex
        val block = document.body.getOrNull(idx) as? Block.ParagraphBlock ?: return false
        val p = block.paragraph
        val start = cmd.selection.start.offset.coerceIn(0, p.length)
        val end = if (cmd.selection.isCollapsed) start else cmd.selection.end.offset.coerceIn(start, p.length)
        val linkText = cmd.displayText.ifBlank { cmd.url }
        val baseProps = p.charPropsAt(start).copy(colorRgb = 0x1D4ED8, underline = Underline.SINGLE)
        val newRuns = mutableListOf<TextRun>()
        newRuns.addAll(p.slice(0, start))
        newRuns.add(TextRun(text = linkText, props = baseProps, hyperlinkUrl = cmd.url))
        newRuns.addAll(p.slice(end, p.length))
        val body = document.body.toMutableList()
        body[idx] = block.copy(paragraph = p.copy(runs = newRuns).normalized())
        document = document.copy(body = body)
        val pos = DocPosition(idx, start + linkText.length)
        selection = DocSelection(pos, pos)
        return true
    }

    private fun insertBlockAfter(afterBlockIndex: Int, newBlock: Block): Boolean {
        val body = document.body.toMutableList()
        val insertIdx = (afterBlockIndex + 1).coerceIn(0, body.size)
        body.add(insertIdx, newBlock)
        if (insertIdx == body.lastIndex && newBlock !is Block.ParagraphBlock) {
            body.add(Block.ParagraphBlock())
        }
        document = document.copy(body = body)
        val nextCursor = DocPosition((insertIdx + 1).coerceAtMost(document.body.lastIndex), 0)
        selection = DocSelection(nextCursor, nextCursor)
        return true
    }

    private fun handleInsertImage(cmd: EditorCommand.InsertImage): Boolean {
        val newMedia = document.media.toMutableMap()
        newMedia[cmd.mediaKey] = cmd.bytes
        val body = document.body.toMutableList()
        val insertIdx = (cmd.afterBlockIndex + 1).coerceIn(0, body.size)
        body.add(
            insertIdx,
            Block.ImageBlock(
                mediaKey = cmd.mediaKey,
                widthPt = cmd.widthPt,
                heightPt = cmd.heightPt,
                altText = cmd.altText
            )
        )
        if (insertIdx == body.lastIndex) {
            body.add(Block.ParagraphBlock())
        }
        document = document.copy(body = body, media = newMedia)
        return true
    }

    private fun handleUpdateImage(cmd: EditorCommand.UpdateImage): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.ImageBlock ?: return false
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(
            widthPt = cmd.widthPt.coerceIn(40f, 540f),
            heightPt = cmd.heightPt.coerceIn(40f, 720f),
            altText = cmd.altText,
            align = cmd.align
        )
        document = document.copy(body = body)
        return true
    }

    private fun handleInsertTable(cmd: EditorCommand.InsertTable): Boolean {
        val table = Table.create(
            rows = cmd.rows,
            cols = cmd.cols,
            totalWidthPt = document.section.contentWidthPt,
            idFactory = ::newBlockId
        )
        return insertBlockAfter(cmd.afterBlockIndex, Block.TableBlock(table = table))
    }

    private fun handleUpdateTableCellText(cmd: EditorCommand.UpdateTableCellText): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.TableBlock ?: return false
        val rows = block.table.rows.toMutableList()
        val row = rows.getOrNull(cmd.rowIndex) ?: return false
        val cells = row.cells.toMutableList()
        val cell = cells.getOrNull(cmd.colIndex) ?: return false
        val firstPara = cell.paragraphs.firstOrNull() ?: Paragraph()
        val updatedCell = cell.copy(paragraphs = listOf(firstPara.withReplacedText(cmd.newText)))
        cells[cmd.colIndex] = updatedCell
        rows[cmd.rowIndex] = row.copy(cells = cells)
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(table = block.table.copy(rows = rows))
        document = document.copy(body = body)
        return true
    }

    private fun handleAddTableRow(cmd: EditorCommand.AddTableRow): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.TableBlock ?: return false
        val cols = block.table.columnCount.coerceAtLeast(1)
        val newRow = TableRow(id = newBlockId(), cells = List(cols) { TableCell(id = newBlockId()) }, props = RowProps())
        val rows = block.table.rows.toMutableList()
        val idx = (cmd.afterRowIndex + 1).coerceIn(0, rows.size)
        rows.add(idx, newRow)
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(table = block.table.copy(rows = rows))
        document = document.copy(body = body)
        return true
    }

    private fun handleDeleteTableRow(cmd: EditorCommand.DeleteTableRow): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.TableBlock ?: return false
        if (block.table.rows.size <= 1) return handleDeleteBlock(cmd.blockIndex)
        val rows = block.table.rows.toMutableList()
        if (cmd.rowIndex !in rows.indices) return false
        rows.removeAt(cmd.rowIndex)
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(table = block.table.copy(rows = rows))
        document = document.copy(body = body)
        return true
    }

    private fun handleAddTableColumn(cmd: EditorCommand.AddTableColumn): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.TableBlock ?: return false
        val widths = block.table.columnWidthsPt.toMutableList()
        val insertIdx = (cmd.afterColIndex + 1).coerceIn(0, widths.size)
        val newWidth = (widths.average().takeIf { !it.isNaN() } ?: 120.0).toFloat()
        widths.add(insertIdx, newWidth)
        val rows = block.table.rows.map { row ->
            val cells = row.cells.toMutableList()
            val cIdx = insertIdx.coerceIn(0, cells.size)
            cells.add(cIdx, TableCell(id = newBlockId()))
            row.copy(cells = cells)
        }
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(table = block.table.copy(columnWidthsPt = widths, rows = rows))
        document = document.copy(body = body)
        return true
    }

    private fun handleDeleteTableColumn(cmd: EditorCommand.DeleteTableColumn): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.TableBlock ?: return false
        if (block.table.columnCount <= 1) return handleDeleteBlock(cmd.blockIndex)
        val widths = block.table.columnWidthsPt.toMutableList()
        if (cmd.colIndex !in widths.indices) return false
        widths.removeAt(cmd.colIndex)
        val rows = block.table.rows.map { row ->
            val cells = row.cells.toMutableList()
            if (cmd.colIndex in cells.indices) cells.removeAt(cmd.colIndex)
            row.copy(cells = cells)
        }
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(table = block.table.copy(columnWidthsPt = widths, rows = rows))
        document = document.copy(body = body)
        return true
    }

    private fun handleSetCellShading(cmd: EditorCommand.SetTableCellShading): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.TableBlock ?: return false
        val rows = block.table.rows.toMutableList()
        val row = rows.getOrNull(cmd.rowIndex) ?: return false
        val cells = row.cells.toMutableList()
        val cell = cells.getOrNull(cmd.colIndex) ?: return false
        cells[cmd.colIndex] = cell.copy(props = cell.props.copy(shadingRgb = cmd.shadingRgb))
        rows[cmd.rowIndex] = row.copy(cells = cells)
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(table = block.table.copy(rows = rows))
        document = document.copy(body = body)
        return true
    }

    private fun handleMergeCellRight(cmd: EditorCommand.MergeCellRight): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.TableBlock ?: return false
        val rows = block.table.rows.toMutableList()
        val row = rows.getOrNull(cmd.rowIndex) ?: return false
        if (cmd.colIndex + 1 >= row.cells.size) return false
        val cells = row.cells.toMutableList()
        val left = cells[cmd.colIndex]
        val right = cells[cmd.colIndex + 1]
        val mergedParagraphs = left.paragraphs + right.paragraphs.filter { it.plainText().isNotEmpty() }
        cells[cmd.colIndex] = left.copy(
            paragraphs = mergedParagraphs.ifEmpty { listOf(Paragraph()) },
            props = left.props.copy(colSpan = left.props.colSpan + right.props.colSpan)
        )
        cells.removeAt(cmd.colIndex + 1)
        rows[cmd.rowIndex] = row.copy(cells = cells)
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(table = block.table.copy(rows = rows))
        document = document.copy(body = body)
        return true
    }

    private fun handleSetColWidth(cmd: EditorCommand.SetTableColumnWidth): Boolean {
        val block = document.body.getOrNull(cmd.blockIndex) as? Block.TableBlock ?: return false
        val widths = block.table.columnWidthsPt.toMutableList()
        if (cmd.colIndex !in widths.indices) return false
        widths[cmd.colIndex] = cmd.widthPt.coerceIn(36f, 450f)
        val body = document.body.toMutableList()
        body[cmd.blockIndex] = block.copy(table = block.table.copy(columnWidthsPt = widths))
        document = document.copy(body = body)
        return true
    }

    private fun handleDeleteBlock(blockIndex: Int): Boolean {
        if (blockIndex !in document.body.indices) return false
        val body = document.body.toMutableList()
        body.removeAt(blockIndex)
        document = document.copy(body = body).ensureNonEmpty()
        val idx = blockIndex.coerceAtMost(document.body.lastIndex)
        selection = DocSelection(DocPosition(idx, 0), DocPosition(idx, 0))
        return true
    }

    private fun handleDeleteRange(sel: DocSelection): Boolean {
        if (sel.isCollapsed) return false
        val start = sel.start
        val end = sel.end
        if (start.blockIndex == end.blockIndex) {
            val block = document.body.getOrNull(start.blockIndex) as? Block.ParagraphBlock ?: return false
            val p = block.paragraph
            val left = p.slice(0, start.offset)
            val right = p.slice(end.offset, p.length)
            val merged = (left + right).ifEmpty { listOf(TextRun("", p.markProps)) }
            val body = document.body.toMutableList()
            body[start.blockIndex] = block.copy(paragraph = p.copy(runs = merged).normalized())
            document = document.copy(body = body)
            selection = DocSelection(start, start)
            return true
        }
        val startBlock = document.body.getOrNull(start.blockIndex) as? Block.ParagraphBlock ?: return false
        val endBlock = document.body.getOrNull(end.blockIndex) as? Block.ParagraphBlock ?: return false
        val headRuns = startBlock.paragraph.slice(0, start.offset)
        val tailRuns = endBlock.paragraph.slice(end.offset, endBlock.paragraph.length)
        val mergedRuns = (headRuns + tailRuns).ifEmpty { listOf(TextRun("", startBlock.paragraph.markProps)) }
        val body = document.body.toMutableList()
        body[start.blockIndex] = startBlock.copy(paragraph = startBlock.paragraph.copy(runs = mergedRuns).normalized())
        for (i in end.blockIndex downTo (start.blockIndex + 1)) {
            if (i in body.indices) body.removeAt(i)
        }
        document = document.copy(body = body).ensureNonEmpty()
        selection = DocSelection(start, start)
        return true
    }
}
