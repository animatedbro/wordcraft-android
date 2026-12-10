package com.artcraft.wordcraft.render

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import com.artcraft.wordcraft.docx.StyleResolver
import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.HighlightColor
import com.artcraft.wordcraft.model.Paragraph
import com.artcraft.wordcraft.model.Underline
import com.artcraft.wordcraft.model.VertAlign
import java.io.OutputStream

object PdfExporter {
    fun export(doc: Document, output: OutputStream) {
        val pdf = PdfDocument()
        try {
            val pageW = doc.section.effectiveWidthPt.toInt().coerceAtLeast(200)
            val pageH = doc.section.effectiveHeightPt.toInt().coerceAtLeast(200)
            val margins = doc.section.margins
            val contentW = (pageW - margins.leftPt - margins.rightPt).toInt().coerceAtLeast(100)
            val bottomLimit = pageH - margins.bottomPt

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
            var page = pdf.startPage(pageInfo)
            var canvas = page.canvas
            var y = margins.topPt

            val listCounters = IntArray(9)

            fun finishAndStartNextPage() {
                drawHeaderFooter(canvas, doc, pageNumber, pageW, pageH)
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = margins.topPt
            }

            for (block in doc.body) {
                when (block) {
                    is Block.PageBreakBlock -> finishAndStartNextPage()
                    is Block.HorizontalRuleBlock -> {
                        if (y + 16f > bottomLimit) finishAndStartNextPage()
                        val paint = Paint().apply {
                            color = Color.rgb(203, 213, 225)
                            strokeWidth = 1f
                        }
                        canvas.drawLine(margins.leftPt, y + 6f, pageW - margins.rightPt, y + 6f, paint)
                        y += 16f
                    }
                    is Block.ImageBlock -> {
                        val bytes = doc.media[block.mediaKey]
                        val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                        val drawW = block.widthPt.coerceAtMost(contentW.toFloat())
                        val drawH = block.heightPt * (drawW / block.widthPt.coerceAtLeast(1f))
                        if (y + drawH > bottomLimit && y > margins.topPt) finishAndStartNextPage()
                        if (bmp != null) {
                            val leftX = when (block.align) {
                                Align.CENTER -> margins.leftPt + (contentW - drawW) / 2f
                                Align.RIGHT -> pageW - margins.rightPt - drawW
                                else -> margins.leftPt
                            }
                            canvas.drawBitmap(bmp, null, RectF(leftX, y, leftX + drawW, y + drawH), null)
                            bmp.recycle()
                        }
                        y += drawH + 8f
                    }
                    is Block.ParagraphBlock -> {
                        val pProps = StyleResolver.resolveParagraphProps(block.paragraph.props, doc.styles)
                        if (pProps.pageBreakBefore == true && y > margins.topPt) {
                            finishAndStartNextPage()
                        }
                        val prefix = computeListPrefix(doc, block.paragraph, listCounters)
                        val indentLeft = (pProps.indentLeftPt ?: 0f)
                        val indentRight = (pProps.indentRightPt ?: 0f)
                        val availW = (contentW - indentLeft - indentRight).toInt().coerceAtLeast(60)
                        val layout = buildParagraphLayout(doc, block.paragraph, prefix, availW)
                        val spaceBefore = pProps.spaceBeforePt ?: 0f
                        val spaceAfter = pProps.spaceAfterPt ?: 6f
                        val totalH = spaceBefore + layout.height + spaceAfter
                        if (y + totalH > bottomLimit && y > margins.topPt) {
                            finishAndStartNextPage()
                        }
                        y += spaceBefore
                        canvas.save()
                        canvas.translate(margins.leftPt + indentLeft, y)
                        layout.draw(canvas)
                        canvas.restore()
                        y += layout.height + spaceAfter
                    }
                    is Block.TableBlock -> {
                        val table = block.table
                        val totalGridW = table.columnWidthsPt.sum().coerceAtLeast(1f)
                        val scale = (contentW.toFloat() / totalGridW).coerceAtMost(1f)
                        val borderPaint = Paint().apply {
                            color = Color.rgb(148, 163, 184)
                            style = Paint.Style.STROKE
                            strokeWidth = 0.75f
                        }
                        val fillPaint = Paint().apply { style = Paint.Style.FILL }

                        for (row in table.rows) {
                            val cellLayouts = mutableListOf<Pair<StaticLayout, Float>>()
                            var maxCellH = 22f
                            var colCursor = 0
                            for (cell in row.cells) {
                                val span = cell.props.colSpan.coerceAtLeast(1)
                                val cellW = (0 until span).sumOf { offset ->
                                    (table.columnWidthsPt.getOrElse(colCursor + offset) { 100f } * scale).toDouble()
                                }.toFloat().coerceAtLeast(32f)
                                colCursor += span
                                val cellText = cell.paragraphs.firstOrNull() ?: Paragraph()
                                val layout = buildParagraphLayout(doc, cellText, "", (cellW - 8f).toInt().coerceAtLeast(20))
                                cellLayouts.add(layout to cellW)
                                maxCellH = maxOf(maxCellH, layout.height + 10f)
                            }
                            if (y + maxCellH > bottomLimit && y > margins.topPt) {
                                finishAndStartNextPage()
                            }
                            var x = margins.leftPt
                            row.cells.forEachIndexed { idx, cell ->
                                val (layout, cellW) = cellLayouts[idx]
                                cell.props.shadingRgb?.let { rgb ->
                                    fillPaint.color = Color.rgb((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
                                    canvas.drawRect(x, y, x + cellW, y + maxCellH, fillPaint)
                                }
                                canvas.drawRect(x, y, x + cellW, y + maxCellH, borderPaint)
                                canvas.save()
                                canvas.translate(x + 4f, y + 5f)
                                layout.draw(canvas)
                                canvas.restore()
                                x += cellW
                            }
                            y += maxCellH
                        }
                        y += 8f
                    }
                }
            }

            drawHeaderFooter(canvas, doc, pageNumber, pageW, pageH)
            pdf.finishPage(page)
            pdf.writeTo(output)
        } finally {
            pdf.close()
        }
    }

    private fun computeListPrefix(doc: Document, p: Paragraph, counters: IntArray): String {
        val num = p.props.numbering ?: return ""
        val lvl = num.level.coerceIn(0, 8)
        counters[lvl]++
        for (i in (lvl + 1)..8) counters[i] = 0
        return doc.numbering.formatLabel(num.numId, lvl, counters) + "  "
    }

    private fun buildParagraphLayout(
        doc: Document,
        paragraph: Paragraph,
        prefix: String,
        widthPx: Int
    ): StaticLayout {
        val pProps = StyleResolver.resolveParagraphProps(paragraph.props, doc.styles)
        val ssb = SpannableStringBuilder()
        if (prefix.isNotEmpty()) ssb.append(prefix)

        for (run in paragraph.runs) {
            val resolved = StyleResolver.resolveCharProps(run.props, paragraph.props.styleId, doc.styles)
            val start = ssb.length
            val text = if (resolved.allCaps == true) run.text.uppercase() else run.text
            ssb.append(text)
            val end = ssb.length
            if (end > start) {
                val style = when {
                    resolved.bold == true && resolved.italic == true -> Typeface.BOLD_ITALIC
                    resolved.bold == true -> Typeface.BOLD
                    resolved.italic == true -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                if (style != Typeface.NORMAL) {
                    ssb.setSpan(StyleSpan(style), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (resolved.underline != null && resolved.underline != Underline.NONE) {
                    ssb.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (resolved.strike == true) {
                    ssb.setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                resolved.colorRgb?.let { rgb ->
                    val color = Color.rgb((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
                    ssb.setSpan(ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                resolved.highlight?.let { hl ->
                    if (hl != HighlightColor.NONE) {
                        ssb.setSpan(BackgroundColorSpan(hl.argb.toInt()), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                val sizePt = resolved.sizePt ?: 11f
                if (sizePt != 11f) {
                    ssb.setSpan(RelativeSizeSpan(sizePt / 11f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                when (resolved.vertAlign) {
                    VertAlign.SUPERSCRIPT -> {
                        ssb.setSpan(SuperscriptSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        ssb.setSpan(RelativeSizeSpan(0.75f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    VertAlign.SUBSCRIPT -> {
                        ssb.setSpan(SubscriptSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        ssb.setSpan(RelativeSizeSpan(0.75f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    else -> Unit
                }
                resolved.font?.let { fontName ->
                    val family = when {
                        fontName.contains("mono", true) || fontName.contains("courier", true) || fontName.contains("consolas", true) -> "monospace"
                        fontName.contains("serif", true) || fontName.contains("times", true) || fontName.contains("georgia", true) -> "serif"
                        else -> "sans-serif"
                    }
                    ssb.setSpan(TypefaceSpan(family), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f
            color = Color.rgb(26, 26, 26)
        }
        val alignment = when (pProps.align) {
            Align.CENTER -> Layout.Alignment.ALIGN_CENTER
            Align.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_NORMAL
        }
        val mult = pProps.lineSpacing?.value ?: 1.15f
        return StaticLayout.Builder.obtain(ssb, 0, ssb.length, paint, widthPx)
            .setAlignment(alignment)
            .setLineSpacing(0f, mult)
            .build()
    }

    private fun drawHeaderFooter(
        canvas: Canvas,
        doc: Document,
        pageNumber: Int,
        pageW: Int,
        pageH: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            color = Color.rgb(100, 116, 139)
        }
        val margins = doc.section.margins
        if (!doc.header.isEmpty()) {
            val hText = buildString {
                append(doc.header.text)
                if (doc.header.showPageNumber) {
                    if (isNotEmpty()) append("  •  ")
                    append(pageNumber)
                }
            }
            drawAlignedLine(canvas, hText, doc.header.align, margins.leftPt, pageW - margins.rightPt, margins.headerPt, paint)
        }
        if (!doc.footer.isEmpty()) {
            val fText = buildString {
                append(doc.footer.text)
                if (doc.footer.showPageNumber) {
                    if (isNotEmpty()) append("  •  ")
                    append(pageNumber)
                }
            }
            drawAlignedLine(canvas, fText, doc.footer.align, margins.leftPt, pageW - margins.rightPt, pageH - margins.footerPt, paint)
        }
    }

    private fun drawAlignedLine(
        canvas: Canvas,
        text: String,
        align: Align,
        left: Float,
        right: Float,
        y: Float,
        paint: Paint
    ) {
        val w = paint.measureText(text)
        val x = when (align) {
            Align.CENTER -> (left + right - w) / 2f
            Align.RIGHT -> right - w
            else -> left
        }
        canvas.drawText(text, x, y, paint)
    }
}
