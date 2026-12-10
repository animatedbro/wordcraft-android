package com.artcraft.wordcraft.docx

import com.artcraft.wordcraft.model.AbstractNum
import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.BorderSpec
import com.artcraft.wordcraft.model.Borders
import com.artcraft.wordcraft.model.CellProps
import com.artcraft.wordcraft.model.CellVAlign
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.CoreProps
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.HeaderFooterContent
import com.artcraft.wordcraft.model.HighlightColor
import com.artcraft.wordcraft.model.Level
import com.artcraft.wordcraft.model.LineSpacing
import com.artcraft.wordcraft.model.LineSpacingRule
import com.artcraft.wordcraft.model.NumFormat
import com.artcraft.wordcraft.model.NumInstance
import com.artcraft.wordcraft.model.NumRef
import com.artcraft.wordcraft.model.Numbering
import com.artcraft.wordcraft.model.PageMargins
import com.artcraft.wordcraft.model.PageOrientation
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.Paragraph
import com.artcraft.wordcraft.model.RowProps
import com.artcraft.wordcraft.model.SectionProps
import com.artcraft.wordcraft.model.Style
import com.artcraft.wordcraft.model.StyleKind
import com.artcraft.wordcraft.model.StyleSheet
import com.artcraft.wordcraft.model.TabAlign
import com.artcraft.wordcraft.model.TabStop
import com.artcraft.wordcraft.model.Table
import com.artcraft.wordcraft.model.TableCell
import com.artcraft.wordcraft.model.TableProps
import com.artcraft.wordcraft.model.TableRow
import com.artcraft.wordcraft.model.TextRun
import com.artcraft.wordcraft.model.Underline
import com.artcraft.wordcraft.model.VMerge
import com.artcraft.wordcraft.model.VertAlign
import com.artcraft.wordcraft.model.newBlockId
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

object DocxReader {
    private const val MAX_ENTRIES = 20_000
    private const val MAX_PART_BYTES = 32 * 1024 * 1024

    private val KNOWN_CORE_PARTS = setOf(
        "[Content_Types].xml",
        "_rels/.rels",
        "word/_rels/document.xml.rels",
        "word/document.xml",
        "word/styles.xml",
        "word/numbering.xml",
        "docProps/core.xml"
    )

    fun read(input: InputStream): Document {
        val entries = LinkedHashMap<String, ByteArray>()
        try {
            ZipInputStream(input).use { zip ->
                var count = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    if (count > MAX_ENTRIES) {
                        throw DocxError.TooLarge("Package contains more than $MAX_ENTRIES entries.")
                    }
                    if (!entry.isDirectory) {
                        val name = entry.name.trimStart('/')
                        if (name.equals("EncryptedPackage", ignoreCase = true) ||
                            name.equals("EncryptionInfo", ignoreCase = true)
                        ) {
                            throw DocxError.EncryptedDocument()
                        }
                        entries[name] = readBounded(zip, name)
                    }
                    zip.closeEntry()
                }
            }
        } catch (e: DocxError) {
            throw e
        } catch (e: Exception) {
            throw DocxError.CorruptedPackage(e.message ?: "Invalid ZIP archive", e)
        }

        val docXml = entries["word/document.xml"]
            ?: throw DocxError.MissingDocumentXml()

        val rels = entries["word/_rels/document.xml.rels"]
            ?.let { parseRelationships(it) }
            ?: emptyMap()

        val styleSheet = entries["word/styles.xml"]
            ?.let { parseStyles(it) }
            ?: StyleSheet.builtin()

        val numbering = entries["word/numbering.xml"]
            ?.let { parseNumbering(it) }
            ?: Numbering.defaultNumbering()

        val core = entries["docProps/core.xml"]
            ?.let { parseCoreProps(it) }
            ?: CoreProps()

        val media = LinkedHashMap<String, ByteArray>()
        val passthrough = LinkedHashMap<String, ByteArray>()

        val bodyResult = parseDocumentXml(docXml, rels)

        var header = HeaderFooterContent()
        var footer = HeaderFooterContent()
        val consumedParts = HashSet(KNOWN_CORE_PARTS)

        bodyResult.headerRelId?.let { rId ->
            rels[rId]?.let { target ->
                val partName = normalizeWordTarget(target)
                entries[partName]?.let { bytes ->
                    header = parseHeaderFooter(bytes)
                    consumedParts.add(partName)
                }
            }
        }
        bodyResult.footerRelId?.let { rId ->
            rels[rId]?.let { target ->
                val partName = normalizeWordTarget(target)
                entries[partName]?.let { bytes ->
                    footer = parseHeaderFooter(bytes)
                    consumedParts.add(partName)
                }
            }
        }

        for ((name, bytes) in entries) {
            when {
                name.startsWith("word/media/") -> media[name] = bytes
                !consumedParts.contains(name) -> passthrough[name] = bytes
            }
        }

        return Document(
            body = bodyResult.blocks,
            section = bodyResult.section,
            styles = styleSheet,
            numbering = numbering,
            header = header,
            footer = footer,
            core = core,
            media = media,
            passthrough = passthrough
        ).ensureNonEmpty()
    }

    private fun readBounded(input: InputStream, name: String): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > MAX_PART_BYTES) {
                throw DocxError.TooLarge("Part $name exceeds 32 MB.")
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun normalizeWordTarget(target: String): String {
        val clean = target.trimStart('/')
        return if (clean.startsWith("word/")) clean else "word/$clean"
    }

    private data class DocBodyResult(
        val blocks: List<Block>,
        val section: SectionProps,
        val headerRelId: String?,
        val footerRelId: String?
    )

    private fun parseRelationships(bytes: ByteArray): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val parser = XmlUtils.newParser(ByteArrayInputStream(bytes))
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "Relationship") {
                val id = XmlUtils.attr(parser, "Id")
                val target = XmlUtils.attr(parser, "Target")
                if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                    map[id] = target
                }
            }
        }
        return map
    }

    private fun parseCoreProps(bytes: ByteArray): CoreProps {
        var title = ""
        var creator = ""
        var subject = ""
        var description = ""
        val parser = XmlUtils.newParser(ByteArrayInputStream(bytes))
        var currentTag: String? = null
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> currentTag = parser.name
                XmlPullParser.TEXT -> {
                    val txt = parser.text ?: ""
                    when (currentTag) {
                        "title" -> title += txt
                        "creator" -> creator += txt
                        "subject" -> subject += txt
                        "description" -> description += txt
                    }
                }
                XmlPullParser.END_TAG -> currentTag = null
            }
        }
        return CoreProps(title = title.trim(), creator = creator.trim(), subject = subject.trim(), description = description.trim())
    }

    private fun parseStyles(bytes: ByteArray): StyleSheet {
        val builtin = StyleSheet.builtin()
        var defaultPara = builtin.docDefaultPara
        var defaultChar = builtin.docDefaultChar
        val styles = LinkedHashMap(builtin.styles)

        val parser = XmlUtils.newParser(ByteArrayInputStream(bytes))
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "docDefaults" -> {
                        val (dp, dc) = parseDocDefaults(parser, defaultPara, defaultChar)
                        defaultPara = dp
                        defaultChar = dc
                    }
                    "style" -> {
                        parseStyleElement(parser)?.let { styles[it.id] = it }
                    }
                }
            }
        }
        return StyleSheet(docDefaultPara = defaultPara, docDefaultChar = defaultChar, styles = styles)
    }

    private fun parseDocDefaults(
        parser: XmlPullParser,
        basePara: ParaProps,
        baseChar: CharProps
    ): Pair<ParaProps, CharProps> {
        var dp = basePara
        var dc = baseChar
        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "docDefaults") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "pPr" -> dp = parseParaProps(parser).mergeOver(dp)
                    "rPr" -> dc = parseCharProps(parser).mergeOver(dc)
                }
            }
        }
        return dp to dc
    }

    private fun parseStyleElement(parser: XmlPullParser): Style? {
        val id = XmlUtils.attr(parser, "styleId") ?: return null
        val kind = StyleKind.fromOoxml(XmlUtils.attr(parser, "type"))
        var name = id
        var basedOn: String? = null
        var nextStyle: String? = null
        var pPr = ParaProps.EMPTY
        var rPr = CharProps.EMPTY

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "style") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "name" -> name = XmlUtils.attr(parser, "val") ?: name
                    "basedOn" -> basedOn = XmlUtils.attr(parser, "val")
                    "next" -> nextStyle = XmlUtils.attr(parser, "val")
                    "pPr" -> pPr = parseParaProps(parser)
                    "rPr" -> rPr = parseCharProps(parser)
                }
            }
        }
        return Style(
            id = id,
            name = name,
            kind = kind,
            basedOn = basedOn,
            nextStyle = nextStyle,
            paraProps = pPr,
            charProps = rPr
        )
    }

    private fun parseNumbering(bytes: ByteArray): Numbering {
        val abstractNums = LinkedHashMap<Int, AbstractNum>()
        val nums = LinkedHashMap<Int, NumInstance>()
        val parser = XmlUtils.newParser(ByteArrayInputStream(bytes))
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "abstractNum" -> {
                        val absId = XmlUtils.attr(parser, "abstractNumId")?.toIntOrNull()
                        if (absId != null) {
                            abstractNums[absId] = parseAbstractNum(parser, absId)
                        }
                    }
                    "num" -> {
                        val numId = XmlUtils.attr(parser, "numId")?.toIntOrNull()
                        var absRef: Int? = null
                        while (true) {
                            val ev = parser.next()
                            if (ev == XmlPullParser.END_DOCUMENT) break
                            if (ev == XmlPullParser.END_TAG && parser.name == "num") break
                            if (ev == XmlPullParser.START_TAG && parser.name == "abstractNumId") {
                                absRef = XmlUtils.attr(parser, "val")?.toIntOrNull()
                            }
                        }
                        if (numId != null && absRef != null) {
                            nums[numId] = NumInstance(numId, absRef)
                        }
                    }
                }
            }
        }
        return if (abstractNums.isEmpty() && nums.isEmpty()) Numbering.defaultNumbering()
        else Numbering(abstractNums, nums)
    }

    private fun parseAbstractNum(parser: XmlPullParser, absId: Int): AbstractNum {
        val levels = LinkedHashMap<Int, Level>()
        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "abstractNum") break
            if (ev == XmlPullParser.START_TAG && parser.name == "lvl") {
                val ilvl = XmlUtils.attr(parser, "ilvl")?.toIntOrNull() ?: 0
                var start = 1
                var format = NumFormat.DECIMAL
                var text = "%${ilvl + 1}."
                var indentLeft = 36f * (ilvl + 1)
                while (true) {
                    val lev = parser.next()
                    if (lev == XmlPullParser.END_DOCUMENT) break
                    if (lev == XmlPullParser.END_TAG && parser.name == "lvl") break
                    if (lev == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "start" -> start = XmlUtils.attr(parser, "val")?.toIntOrNull() ?: 1
                            "numFmt" -> format = NumFormat.fromOoxml(XmlUtils.attr(parser, "val"))
                            "lvlText" -> text = XmlUtils.attr(parser, "val") ?: text
                            "ind" -> {
                                val left = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "left") ?: XmlUtils.attr(parser, "start"))
                                if (left != null) indentLeft = left
                            }
                        }
                    }
                }
                levels[ilvl] = Level(ilvl = ilvl, start = start, format = format, text = text, indentLeftPt = indentLeft)
            }
        }
        return AbstractNum(absId, levels)
    }

    private fun parseHeaderFooter(bytes: ByteArray): HeaderFooterContent {
        val sb = StringBuilder()
        var align = Align.CENTER
        var hasPageNum = false
        val parser = XmlUtils.newParser(ByteArrayInputStream(bytes))
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "jc" -> align = Align.fromOoxml(XmlUtils.attr(parser, "val"))
                    "t" -> {
                        if (parser.next() == XmlPullParser.TEXT) {
                            sb.append(parser.text ?: "")
                        }
                    }
                    "instrText" -> {
                        if (parser.next() == XmlPullParser.TEXT) {
                            val instr = parser.text ?: ""
                            if (instr.contains("PAGE", ignoreCase = true)) {
                                hasPageNum = true
                            }
                        }
                    }
                }
            }
        }
        return HeaderFooterContent(text = sb.toString().trim(), align = align, showPageNumber = hasPageNum)
    }

    private fun parseDocumentXml(bytes: ByteArray, rels: Map<String, String>): DocBodyResult {
        val blocks = mutableListOf<Block>()
        var section = SectionProps()
        var headerRelId: String? = null
        var footerRelId: String? = null

        val parser = XmlUtils.newParser(ByteArrayInputStream(bytes))
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "body") {
                while (true) {
                    val ev = parser.next()
                    if (ev == XmlPullParser.END_DOCUMENT) break
                    if (ev == XmlPullParser.END_TAG && parser.name == "body") break
                    if (ev == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "p" -> blocks.addAll(parseParagraphAsBlocks(parser, rels))
                            "tbl" -> blocks.add(Block.TableBlock(table = parseTable(parser, rels)))
                            "sectPr" -> {
                                val (sec, hId, fId) = parseSectPr(parser)
                                section = sec
                                if (hId != null) headerRelId = hId
                                if (fId != null) footerRelId = fId
                            }
                            else -> XmlUtils.skipElement(parser)
                        }
                    }
                }
            }
        }
        return DocBodyResult(blocks, section, headerRelId, footerRelId)
    }

    private fun parseParagraphAsBlocks(parser: XmlPullParser, rels: Map<String, String>): List<Block> {
        val out = mutableListOf<Block>()
        var paraProps = ParaProps.EMPTY
        val runs = mutableListOf<TextRun>()
        var hasHorizontalRule = false
        var hasPageBreak = false

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "p") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "pPr" -> paraProps = parseParaProps(parser)
                    "r" -> {
                        val rResult = parseRun(parser, rels)
                        if (rResult.isHorizontalRule) hasHorizontalRule = true
                        if (rResult.hasPageBreak) hasPageBreak = true
                        rResult.imageBlock?.let { out.add(it) }
                        if (rResult.run.text.isNotEmpty()) runs.add(rResult.run)
                    }
                    "hyperlink" -> {
                        val rId = XmlUtils.attr(parser, "id")
                        val url = rId?.let { rels[it] }
                        while (true) {
                            val hev = parser.next()
                            if (hev == XmlPullParser.END_DOCUMENT) break
                            if (hev == XmlPullParser.END_TAG && parser.name == "hyperlink") break
                            if (hev == XmlPullParser.START_TAG && parser.name == "r") {
                                val rResult = parseRun(parser, rels)
                                if (rResult.run.text.isNotEmpty()) {
                                    runs.add(rResult.run.copy(hyperlinkUrl = url))
                                }
                            }
                        }
                    }
                    "sectPr" -> XmlUtils.skipElement(parser)
                }
            }
        }

        if (hasHorizontalRule && runs.isEmpty()) {
            out.add(Block.HorizontalRuleBlock())
            return out
        }
        if (runs.isNotEmpty() || out.isEmpty()) {
            val p = Paragraph(runs = if (runs.isEmpty()) listOf(TextRun("")) else runs, props = paraProps).normalized()
            out.add(0, Block.ParagraphBlock(paragraph = p))
        }
        if (hasPageBreak) {
            out.add(Block.PageBreakBlock())
        }
        return out
    }

    private data class RunParseResult(
        val run: TextRun,
        val imageBlock: Block.ImageBlock? = null,
        val hasPageBreak: Boolean = false,
        val isHorizontalRule: Boolean = false
    )

    private fun parseRun(parser: XmlPullParser, rels: Map<String, String>): RunParseResult {
        var charProps = CharProps.EMPTY
        val sb = StringBuilder()
        var imageBlock: Block.ImageBlock? = null
        var hasPageBreak = false
        var isHr = false

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "r") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "rPr" -> charProps = parseCharProps(parser)
                    "t", "delText" -> {
                        if (parser.next() == XmlPullParser.TEXT) {
                            sb.append(parser.text ?: "")
                        }
                    }
                    "tab" -> sb.append('	')
                    "br", "cr" -> {
                        val type = XmlUtils.attr(parser, "type")
                        if (type.equals("page", ignoreCase = true)) {
                            hasPageBreak = true
                        } else {
                            sb.append('\n')
                        }
                    }
                    "drawing" -> imageBlock = parseDrawing(parser, rels)
                    "pict" -> {
                        while (true) {
                            val pev = parser.next()
                            if (pev == XmlPullParser.END_DOCUMENT) break
                            if (pev == XmlPullParser.END_TAG && parser.name == "pict") break
                            if (pev == XmlPullParser.START_TAG && XmlUtils.attr(parser, "hr") != null) {
                                isHr = true
                            }
                        }
                    }
                    else -> XmlUtils.skipElement(parser)
                }
            }
        }
        return RunParseResult(
            run = TextRun(text = sb.toString(), props = charProps),
            imageBlock = imageBlock,
            hasPageBreak = hasPageBreak,
            isHorizontalRule = isHr
        )
    }

    private fun parseDrawing(parser: XmlPullParser, rels: Map<String, String>): Block.ImageBlock? {
        var widthPt = 240f
        var heightPt = 180f
        var altText = ""
        var mediaKey: String? = null

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "drawing") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "extent" -> {
                        XmlUtils.attr(parser, "cx")?.toLongOrNull()?.let { widthPt = XmlUtils.emuToPt(it).coerceIn(24f, 600f) }
                        XmlUtils.attr(parser, "cy")?.toLongOrNull()?.let { heightPt = XmlUtils.emuToPt(it).coerceIn(24f, 800f) }
                    }
                    "docPr" -> {
                        altText = XmlUtils.attr(parser, "descr") ?: XmlUtils.attr(parser, "name") ?: altText
                    }
                    "blip" -> {
                        val rId = XmlUtils.attr(parser, "embed")
                        val target = rId?.let { rels[it] }
                        if (target != null) {
                            mediaKey = normalizeWordTarget(target)
                        }
                    }
                }
            }
        }
        return mediaKey?.let {
            Block.ImageBlock(
                id = newBlockId(),
                mediaKey = it,
                widthPt = widthPt,
                heightPt = heightPt,
                altText = altText
            )
        }
    }

    private fun parseParaProps(parser: XmlPullParser): ParaProps {
        var styleId: String? = null
        var align: Align? = null
        var indentLeft: Float? = null
        var indentRight: Float? = null
        var indentFirst: Float? = null
        var spaceBefore: Float? = null
        var spaceAfter: Float? = null
        var lineSpacing: LineSpacing? = null
        var keepNext: Boolean? = null
        var keepLines: Boolean? = null
        var pageBreakBefore: Boolean? = null
        var outlineLevel: Int? = null
        var numbering: NumRef? = null
        var shadingRgb: Int? = null
        var borders: Borders? = null
        var tabs: MutableList<TabStop>? = null
        var rtl: Boolean? = null

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "pPr") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "pStyle" -> styleId = XmlUtils.attr(parser, "val")
                    "jc" -> align = Align.fromOoxml(XmlUtils.attr(parser, "val"))
                    "ind" -> {
                        indentLeft = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "left") ?: XmlUtils.attr(parser, "start")) ?: indentLeft
                        indentRight = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "right") ?: XmlUtils.attr(parser, "end")) ?: indentRight
                        val first = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "firstLine"))
                        val hanging = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "hanging"))
                        indentFirst = first ?: hanging?.let { -it } ?: indentFirst
                    }
                    "spacing" -> {
                        spaceBefore = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "before")) ?: spaceBefore
                        spaceAfter = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "after")) ?: spaceAfter
                        val lineRaw = XmlUtils.attr(parser, "line")
                        val ruleRaw = XmlUtils.attr(parser, "lineRule")
                        if (lineRaw != null) {
                            val rule = LineSpacingRule.fromOoxml(ruleRaw)
                            val value = if (rule == LineSpacingRule.AUTO) {
                                (lineRaw.toFloatOrNull() ?: 240f) / 240f
                            } else {
                                XmlUtils.parseMeasurePt(lineRaw) ?: 14f
                            }
                            lineSpacing = LineSpacing(value, rule)
                        }
                    }
                    "keepNext" -> keepNext = XmlUtils.parseOnOff(parser)
                    "keepLines" -> keepLines = XmlUtils.parseOnOff(parser)
                    "pageBreakBefore" -> pageBreakBefore = XmlUtils.parseOnOff(parser)
                    "outlineLvl" -> outlineLevel = XmlUtils.attr(parser, "val")?.toIntOrNull()
                    "bidi" -> rtl = XmlUtils.parseOnOff(parser)
                    "shd" -> shadingRgb = XmlUtils.parseHexRgb(XmlUtils.attr(parser, "fill"))
                    "pBdr" -> borders = parseBorders(parser, "pBdr")
                    "tabs" -> {
                        val list = mutableListOf<TabStop>()
                        while (true) {
                            val tev = parser.next()
                            if (tev == XmlPullParser.END_DOCUMENT) break
                            if (tev == XmlPullParser.END_TAG && parser.name == "tabs") break
                            if (tev == XmlPullParser.START_TAG && parser.name == "tab") {
                                val pos = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "pos"))
                                if (pos != null) {
                                    list.add(
                                        TabStop(
                                            positionPt = pos,
                                            align = TabAlign.fromOoxml(XmlUtils.attr(parser, "val")),
                                            leader = XmlUtils.attr(parser, "leader")
                                        )
                                    )
                                }
                            }
                        }
                        tabs = list
                    }
                    "numPr" -> {
                        var numId: Int? = null
                        var ilvl = 0
                        while (true) {
                            val nev = parser.next()
                            if (nev == XmlPullParser.END_DOCUMENT) break
                            if (nev == XmlPullParser.END_TAG && parser.name == "numPr") break
                            if (nev == XmlPullParser.START_TAG) {
                                when (parser.name) {
                                    "numId" -> numId = XmlUtils.attr(parser, "val")?.toIntOrNull()
                                    "ilvl" -> ilvl = XmlUtils.attr(parser, "val")?.toIntOrNull() ?: 0
                                }
                            }
                        }
                        if (numId != null && numId > 0) {
                            numbering = NumRef(numId, ilvl)
                        }
                    }
                    "rPr" -> XmlUtils.skipElement(parser)
                }
            }
        }
        return ParaProps(
            styleId = styleId,
            align = align,
            indentLeftPt = indentLeft,
            indentRightPt = indentRight,
            indentFirstPt = indentFirst,
            spaceBeforePt = spaceBefore,
            spaceAfterPt = spaceAfter,
            lineSpacing = lineSpacing,
            keepNext = keepNext,
            keepLines = keepLines,
            pageBreakBefore = pageBreakBefore,
            outlineLevel = outlineLevel,
            numbering = numbering,
            shadingRgb = shadingRgb,
            borders = borders,
            tabs = tabs,
            rtl = rtl
        )
    }

    private fun parseCharProps(parser: XmlPullParser): CharProps {
        var styleId: String? = null
        var font: String? = null
        var sizePt: Float? = null
        var bold: Boolean? = null
        var italic: Boolean? = null
        var underline: Underline? = null
        var strike: Boolean? = null
        var colorRgb: Int? = null
        var highlight: HighlightColor? = null
        var vertAlign: VertAlign? = null
        var allCaps: Boolean? = null
        var smallCaps: Boolean? = null
        var shadingRgb: Int? = null

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "rPr") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "rStyle" -> styleId = XmlUtils.attr(parser, "val")
                    "rFonts" -> {
                        font = XmlUtils.attr(parser, "ascii")
                            ?: XmlUtils.attr(parser, "hAnsi")
                            ?: XmlUtils.attr(parser, "cs")
                            ?: font
                    }
                    "sz" -> {
                        sizePt = XmlUtils.attr(parser, "val")?.toFloatOrNull()?.div(2f)
                            ?: XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "val"), 2f)
                    }
                    "b" -> bold = XmlUtils.parseOnOff(parser)
                    "i" -> italic = XmlUtils.parseOnOff(parser)
                    "u" -> underline = Underline.fromOoxml(XmlUtils.attr(parser, "val") ?: "single")
                    "strike", "dstrike" -> strike = XmlUtils.parseOnOff(parser)
                    "color" -> colorRgb = XmlUtils.parseHexRgb(XmlUtils.attr(parser, "val"))
                    "highlight" -> highlight = HighlightColor.fromOoxml(XmlUtils.attr(parser, "val"))
                    "vertAlign" -> vertAlign = VertAlign.fromOoxml(XmlUtils.attr(parser, "val"))
                    "caps" -> allCaps = XmlUtils.parseOnOff(parser)
                    "smallCaps" -> smallCaps = XmlUtils.parseOnOff(parser)
                    "shd" -> shadingRgb = XmlUtils.parseHexRgb(XmlUtils.attr(parser, "fill"))
                }
            }
        }
        return CharProps(
            styleId = styleId,
            font = font,
            sizePt = sizePt,
            bold = bold,
            italic = italic,
            underline = underline,
            strike = strike,
            colorRgb = colorRgb,
            highlight = highlight,
            vertAlign = vertAlign,
            allCaps = allCaps,
            smallCaps = smallCaps,
            shadingRgb = shadingRgb
        )
    }

    private fun parseBorders(parser: XmlPullParser, closingTag: String): Borders {
        var top: BorderSpec? = null
        var bottom: BorderSpec? = null
        var left: BorderSpec? = null
        var right: BorderSpec? = null
        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == closingTag) break
            if (ev == XmlPullParser.START_TAG) {
                val style = XmlUtils.attr(parser, "val") ?: "single"
                if (style != "none" && style != "nil") {
                    val spec = BorderSpec(
                        style = style,
                        sizeEighthsPt = XmlUtils.attr(parser, "sz")?.toIntOrNull() ?: 4,
                        colorRgb = XmlUtils.parseHexRgb(XmlUtils.attr(parser, "color")) ?: 0x000000
                    )
                    when (parser.name) {
                        "top" -> top = spec
                        "bottom" -> bottom = spec
                        "left", "start" -> left = spec
                        "right", "end" -> right = spec
                    }
                }
            }
        }
        return Borders(top, bottom, left, right)
    }

    private fun parseTable(parser: XmlPullParser, rels: Map<String, String>): Table {
        val grid = mutableListOf<Float>()
        val rows = mutableListOf<TableRow>()
        var tableProps = TableProps()

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "tbl") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "tblPr" -> {
                        var styleId: String? = null
                        var align = Align.LEFT
                        var borders = tableProps.borders
                        while (true) {
                            val pev = parser.next()
                            if (pev == XmlPullParser.END_DOCUMENT) break
                            if (pev == XmlPullParser.END_TAG && parser.name == "tblPr") break
                            if (pev == XmlPullParser.START_TAG) {
                                when (parser.name) {
                                    "tblStyle" -> styleId = XmlUtils.attr(parser, "val")
                                    "jc" -> align = Align.fromOoxml(XmlUtils.attr(parser, "val"))
                                    "tblBorders" -> borders = parseBorders(parser, "tblBorders")
                                }
                            }
                        }
                        tableProps = tableProps.copy(styleId = styleId, align = align, borders = borders)
                    }
                    "tblGrid" -> {
                        while (true) {
                            val gev = parser.next()
                            if (gev == XmlPullParser.END_DOCUMENT) break
                            if (gev == XmlPullParser.END_TAG && parser.name == "tblGrid") break
                            if (gev == XmlPullParser.START_TAG && parser.name == "gridCol") {
                                val w = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "w")) ?: 120f
                                grid.add(w)
                            }
                        }
                    }
                    "tr" -> rows.add(parseTableRow(parser, rels))
                }
            }
        }

        val colCount = maxOf(grid.size, rows.maxOfOrNull { row -> row.cells.sumOf { it.props.colSpan } } ?: 1)
        val finalGrid = if (grid.size == colCount) grid else List(colCount) { 468f / colCount.coerceAtLeast(1) }
        return Table(columnWidthsPt = finalGrid, rows = rows, props = tableProps)
    }

    private fun parseTableRow(parser: XmlPullParser, rels: Map<String, String>): TableRow {
        val cells = mutableListOf<TableCell>()
        var isHeader = false
        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "tr") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "trPr" -> {
                        while (true) {
                            val rev = parser.next()
                            if (rev == XmlPullParser.END_DOCUMENT) break
                            if (rev == XmlPullParser.END_TAG && parser.name == "trPr") break
                            if (rev == XmlPullParser.START_TAG && parser.name == "tblHeader") {
                                isHeader = XmlUtils.parseOnOff(parser)
                            }
                        }
                    }
                    "tc" -> cells.add(parseTableCell(parser, rels))
                }
            }
        }
        return TableRow(id = newBlockId(), cells = cells, props = RowProps(isHeader = isHeader))
    }

    private fun parseTableCell(parser: XmlPullParser, rels: Map<String, String>): TableCell {
        val paragraphs = mutableListOf<Paragraph>()
        var colSpan = 1
        var vMerge = VMerge.NONE
        var shadingRgb: Int? = null
        var vAlign = CellVAlign.TOP
        var widthPt: Float? = null

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "tc") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "tcPr" -> {
                        while (true) {
                            val cev = parser.next()
                            if (cev == XmlPullParser.END_DOCUMENT) break
                            if (cev == XmlPullParser.END_TAG && parser.name == "tcPr") break
                            if (cev == XmlPullParser.START_TAG) {
                                when (parser.name) {
                                    "gridSpan" -> colSpan = (XmlUtils.attr(parser, "val")?.toIntOrNull() ?: 1).coerceIn(1, 63)
                                    "vMerge" -> {
                                        val v = XmlUtils.attr(parser, "val")
                                        vMerge = if (v == "restart") VMerge.RESTART else VMerge.CONTINUE
                                    }
                                    "shd" -> shadingRgb = XmlUtils.parseHexRgb(XmlUtils.attr(parser, "fill"))
                                    "vAlign" -> vAlign = CellVAlign.fromOoxml(XmlUtils.attr(parser, "val"))
                                    "tcW" -> widthPt = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "w"))
                                }
                            }
                        }
                    }
                    "p" -> {
                        val blocks = parseParagraphAsBlocks(parser, rels)
                        for (b in blocks) {
                            if (b is Block.ParagraphBlock) paragraphs.add(b.paragraph)
                        }
                    }
                    else -> XmlUtils.skipElement(parser)
                }
            }
        }
        return TableCell(
            id = newBlockId(),
            paragraphs = if (paragraphs.isEmpty()) listOf(Paragraph()) else paragraphs,
            props = CellProps(colSpan = colSpan, vMerge = vMerge, shadingRgb = shadingRgb, vAlign = vAlign, widthPt = widthPt)
        )
    }

    private fun parseSectPr(parser: XmlPullParser): Triple<SectionProps, String?, String?> {
        var pageW = 612f
        var pageH = 792f
        var orientation = PageOrientation.PORTRAIT
        var margins = PageMargins()
        var cols = 1
        var headerRelId: String? = null
        var footerRelId: String? = null

        while (true) {
            val ev = parser.next()
            if (ev == XmlPullParser.END_DOCUMENT) break
            if (ev == XmlPullParser.END_TAG && parser.name == "sectPr") break
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "pgSz" -> {
                        pageW = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "w")) ?: pageW
                        pageH = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "h")) ?: pageH
                        val orient = XmlUtils.attr(parser, "orient")
                        orientation = if (orient.equals("landscape", ignoreCase = true) || pageW > pageH) {
                            PageOrientation.LANDSCAPE
                        } else {
                            PageOrientation.PORTRAIT
                        }
                    }
                    "pgMar" -> {
                        margins = PageMargins(
                            topPt = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "top")) ?: margins.topPt,
                            bottomPt = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "bottom")) ?: margins.bottomPt,
                            leftPt = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "left")) ?: margins.leftPt,
                            rightPt = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "right")) ?: margins.rightPt,
                            headerPt = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "header")) ?: margins.headerPt,
                            footerPt = XmlUtils.parseMeasurePt(XmlUtils.attr(parser, "footer")) ?: margins.footerPt
                        )
                    }
                    "cols" -> cols = XmlUtils.attr(parser, "num")?.toIntOrNull()?.coerceIn(1, 4) ?: 1
                    "headerReference" -> {
                        val type = XmlUtils.attr(parser, "type") ?: "default"
                        if (type == "default" || headerRelId == null) {
                            headerRelId = XmlUtils.attr(parser, "id")
                        }
                    }
                    "footerReference" -> {
                        val type = XmlUtils.attr(parser, "type") ?: "default"
                        if (type == "default" || footerRelId == null) {
                            footerRelId = XmlUtils.attr(parser, "id")
                        }
                    }
                }
            }
        }
        return Triple(
            SectionProps(pageWidthPt = pageW, pageHeightPt = pageH, orientation = orientation, margins = margins, columns = cols),
            headerRelId,
            footerRelId
        )
    }
}
