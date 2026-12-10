package com.artcraft.wordcraft.editor

import androidx.compose.runtime.Immutable

import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document

@Immutable
data class DocumentStats(
    val wordCount: Int,
    val charCountWithSpaces: Int,
    val charCountWithoutSpaces: Int,
    val paragraphCount: Int,
    val estimatedPages: Int,
    val readingTimeMinutes: Int
)

@Immutable
data class OutlineItem(
    val blockIndex: Int,
    val level: Int,
    val title: String
)

object DocumentStatsCalculator {
    fun compute(doc: Document): DocumentStats {
        var words = 0
        var charsWithSpaces = 0
        var charsNoSpaces = 0
        var paragraphs = 0

        fun countText(text: String) {
            charsWithSpaces += text.length
            charsNoSpaces += text.count { !it.isWhitespace() }
            if (text.isNotBlank()) {
                words += text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
            }
        }

        for (block in doc.body) {
            when (block) {
                is Block.ParagraphBlock -> {
                    paragraphs++
                    countText(block.paragraph.plainText())
                }
                is Block.TableBlock -> {
                    for (row in block.table.rows) {
                        for (cell in row.cells) {
                            for (p in cell.paragraphs) {
                                paragraphs++
                                countText(p.plainText())
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        val pageBreaks = doc.body.count { it is Block.PageBreakBlock }
        val estimatedPages = maxOf(1, (words / 300) + 1 + pageBreaks)
        val readingMinutes = maxOf(1, kotlin.math.ceil(words / 200.0).toInt())

        return DocumentStats(
            wordCount = words,
            charCountWithSpaces = charsWithSpaces,
            charCountWithoutSpaces = charsNoSpaces,
            paragraphCount = paragraphs,
            estimatedPages = estimatedPages,
            readingTimeMinutes = readingMinutes
        )
    }

    fun extractOutline(doc: Document): List<OutlineItem> {
        val items = mutableListOf<OutlineItem>()
        doc.body.forEachIndexed { idx, block ->
            if (block is Block.ParagraphBlock) {
                val styleId = block.paragraph.props.styleId
                val level = when (styleId) {
                    "Title" -> 0
                    "Heading1" -> 1
                    "Heading2" -> 2
                    "Heading3" -> 3
                    else -> block.paragraph.props.outlineLevel?.plus(1)
                }
                val text = block.paragraph.plainText().trim()
                if (level != null && text.isNotEmpty()) {
                    items.add(OutlineItem(blockIndex = idx, level = level, title = text))
                }
            }
        }
        return items
    }
}
