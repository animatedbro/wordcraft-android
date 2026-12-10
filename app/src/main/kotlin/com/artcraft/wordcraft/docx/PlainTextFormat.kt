package com.artcraft.wordcraft.docx

import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document

object PlainTextFormat {
    fun read(text: String, defaultFont: String = "Calibri", defaultSizePt: Float = 11f): Document =
        Document.fromPlainText(text, defaultFont, defaultSizePt)

    fun write(doc: Document): String = buildString {
        doc.body.forEachIndexed { index, block ->
            if (index > 0) append('\n')
            when (block) {
                is Block.ParagraphBlock -> append(block.paragraph.plainText())
                is Block.TableBlock -> {
                    for (row in block.table.rows) {
                        append(row.cells.joinToString("	") { it.plainText() })
                        append('\n')
                    }
                }
                is Block.ImageBlock -> append("[Image: ${block.altText.ifBlank { "Picture" }}]")
                is Block.PageBreakBlock -> append("\n---\n")
                is Block.HorizontalRuleBlock -> append("---")
            }
        }
    }
}
