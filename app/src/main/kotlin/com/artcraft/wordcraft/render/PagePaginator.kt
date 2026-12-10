package com.artcraft.wordcraft.render

import com.artcraft.wordcraft.docx.StyleResolver
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document

data class PageSlice(
    val pageNumber: Int,
    val blockIndices: List<Int>
)

object PagePaginator {
    /**
     * Fast, deterministic block-level pagination approximation for Print Layout preview.
     * Exact line-by-line pagination is performed during PDF export via StaticLayout.
     */
    fun paginate(doc: Document): List<PageSlice> {
        val availableHeightPt = doc.section.contentHeightPt
        val pages = mutableListOf<PageSlice>()
        var currentIndices = mutableListOf<Int>()
        var usedHeightPt = 0f

        doc.body.forEachIndexed { idx, block ->
            if (block is Block.PageBreakBlock) {
                pages.add(PageSlice(pages.size + 1, currentIndices.toList()))
                currentIndices = mutableListOf()
                usedHeightPt = 0f
                return@forEachIndexed
            }

            if (block is Block.ParagraphBlock) {
                val pProps = StyleResolver.resolveParagraphProps(block.paragraph.props, doc.styles)
                if (pProps.pageBreakBefore == true && currentIndices.isNotEmpty()) {
                    pages.add(PageSlice(pages.size + 1, currentIndices.toList()))
                    currentIndices = mutableListOf()
                    usedHeightPt = 0f
                }
            }

            val estHeight = estimateBlockHeightPt(doc, block)
            if (currentIndices.isNotEmpty() && usedHeightPt + estHeight > availableHeightPt) {
                pages.add(PageSlice(pages.size + 1, currentIndices.toList()))
                currentIndices = mutableListOf()
                usedHeightPt = 0f
            }

            currentIndices.add(idx)
            usedHeightPt += estHeight
        }

        if (currentIndices.isNotEmpty() || pages.isEmpty()) {
            pages.add(PageSlice(pages.size + 1, currentIndices.toList()))
        }
        return pages
    }

    private fun estimateBlockHeightPt(doc: Document, block: Block): Float = when (block) {
        is Block.ParagraphBlock -> {
            val pProps = StyleResolver.resolveParagraphProps(block.paragraph.props, doc.styles)
            val cProps = StyleResolver.resolveCharProps(
                block.paragraph.charPropsAt(0),
                block.paragraph.props.styleId,
                doc.styles
            )
            val fontSize = cProps.sizePt ?: 11f
            val lineHeight = fontSize * (pProps.lineSpacing?.value ?: 1.15f) * 1.25f
            val charsPerLine = ((doc.section.contentWidthPt - (pProps.indentLeftPt ?: 0f)) / (fontSize * 0.52f))
                .toInt().coerceAtLeast(15)
            val textLen = block.paragraph.length.coerceAtLeast(1)
            val lines = ((textLen + charsPerLine - 1) / charsPerLine).coerceAtLeast(1)
            lines * lineHeight + (pProps.spaceBeforePt ?: 0f) + (pProps.spaceAfterPt ?: 6f)
        }
        is Block.TableBlock -> {
            val rowCount = block.table.rows.size.coerceAtLeast(1)
            rowCount * 28f + 16f
        }
        is Block.ImageBlock -> block.heightPt + 12f
        is Block.HorizontalRuleBlock -> 16f
        is Block.PageBreakBlock -> 0f
    }
}
