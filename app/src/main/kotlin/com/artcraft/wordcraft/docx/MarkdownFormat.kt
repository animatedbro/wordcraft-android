package com.artcraft.wordcraft.docx

import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.NumRef
import com.artcraft.wordcraft.model.Numbering
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.Paragraph
import com.artcraft.wordcraft.model.TextRun

object MarkdownFormat {
    fun read(md: String, defaultFont: String = "Calibri", defaultSizePt: Float = 11f): Document {
        val base = CharProps(font = defaultFont, sizePt = defaultSizePt)
        val blocks = mutableListOf<Block>()
        for (rawLine in md.replace("\r\n", "\n").split('\n')) {
            val line = rawLine.trimEnd()
            when {
                line == "---" || line == "***" -> blocks.add(Block.HorizontalRuleBlock())
                line.startsWith("### ") -> blocks.add(Block.ParagraphBlock(paragraph = parseInline(line.drop(4), base, ParaProps(styleId = "Heading3"))))
                line.startsWith("## ") -> blocks.add(Block.ParagraphBlock(paragraph = parseInline(line.drop(3), base, ParaProps(styleId = "Heading2"))))
                line.startsWith("# ") -> blocks.add(Block.ParagraphBlock(paragraph = parseInline(line.drop(2), base, ParaProps(styleId = "Heading1"))))
                line.startsWith("> ") -> blocks.add(Block.ParagraphBlock(paragraph = parseInline(line.drop(2), base, ParaProps(styleId = "Quote"))))
                line.startsWith("- ") || line.startsWith("* ") -> {
                    blocks.add(
                        Block.ParagraphBlock(
                            paragraph = parseInline(
                                line.drop(2),
                                base,
                                ParaProps(numbering = NumRef(Numbering.BULLET_NUM_ID, 0), indentLeftPt = 36f)
                            )
                        )
                    )
                }
                line.matches(Regex("^\\d+\\.\\s+.*")) -> {
                    val content = line.replaceFirst(Regex("^\\d+\\.\\s+"), "")
                    blocks.add(
                        Block.ParagraphBlock(
                            paragraph = parseInline(
                                content,
                                base,
                                ParaProps(numbering = NumRef(Numbering.DECIMAL_NUM_ID, 0), indentLeftPt = 36f)
                            )
                        )
                    )
                }
                else -> blocks.add(Block.ParagraphBlock(paragraph = parseInline(line, base, ParaProps.EMPTY)))
            }
        }
        return Document(body = blocks).ensureNonEmpty()
    }

    private fun parseInline(text: String, base: CharProps, paraProps: ParaProps): Paragraph {
        if (text.isEmpty()) return Paragraph(runs = listOf(TextRun("", base)), props = paraProps)
        val runs = mutableListOf<TextRun>()
        var i = 0
        val buf = StringBuilder()
        fun flush(props: CharProps = base) {
            if (buf.isNotEmpty()) {
                runs.add(TextRun(buf.toString(), props))
                buf.setLength(0)
            }
        }
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end != -1) {
                        flush()
                        runs.add(TextRun(text.substring(i + 2, end), base.copy(bold = true)))
                        i = end + 2
                        continue
                    }
                }
                text[i] == '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end != -1) {
                        flush()
                        runs.add(TextRun(text.substring(i + 1, end), base.copy(italic = true)))
                        i = end + 1
                        continue
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end != -1) {
                        flush()
                        runs.add(TextRun(text.substring(i + 1, end), base.copy(font = "JetBrains Mono")))
                        i = end + 1
                        continue
                    }
                }
            }
            buf.append(text[i])
            i++
        }
        flush()
        return Paragraph(runs = if (runs.isEmpty()) listOf(TextRun("", base)) else runs, props = paraProps).normalized()
    }

    fun write(doc: Document): String = buildString {
        doc.body.forEachIndexed { index, block ->
            if (index > 0) append('\n')
            when (block) {
                is Block.ParagraphBlock -> {
                    val p = block.paragraph
                    val prefix = when (p.props.styleId) {
                        "Title", "Heading1" -> "# "
                        "Heading2" -> "## "
                        "Heading3" -> "### "
                        "Quote" -> "> "
                        else -> when {
                            p.props.numbering != null && doc.numbering.isBullet(p.props.numbering.numId, p.props.numbering.level) -> "- "
                            p.props.numbering != null -> "1. "
                            else -> ""
                        }
                    }
                    append(prefix)
                    for (run in p.runs) {
                        val t = run.text
                        val wrapped = when {
                            run.hyperlinkUrl != null -> "[$t](${run.hyperlinkUrl})"
                            run.props.bold == true && run.props.italic == true -> "***$t***"
                            run.props.bold == true -> "**$t**"
                            run.props.italic == true -> "*$t*"
                            run.props.strike == true -> "~~$t~~"
                            else -> t
                        }
                        append(wrapped)
                    }
                }
                is Block.HorizontalRuleBlock -> append("---")
                is Block.PageBreakBlock -> append("\n---\n")
                is Block.ImageBlock -> append("![${block.altText}](${block.mediaKey})")
                is Block.TableBlock -> {
                    block.table.rows.forEachIndexed { rIdx, row ->
                        append("| ")
                        append(row.cells.joinToString(" | ") { it.plainText().replace("\n", " ") })
                        append(" |\n")
                        if (rIdx == 0) {
                            append("| ")
                            append(row.cells.joinToString(" | ") { "---" })
                            append(" |\n")
                        }
                    }
                }
            }
        }
    }
}
