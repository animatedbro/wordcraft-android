package com.artcraft.wordcraft.docx

import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Borders
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.HeaderFooterContent
import com.artcraft.wordcraft.model.HighlightColor
import com.artcraft.wordcraft.model.LineSpacingRule
import com.artcraft.wordcraft.model.PageOrientation
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.Paragraph
import com.artcraft.wordcraft.model.Table
import com.artcraft.wordcraft.model.Underline
import com.artcraft.wordcraft.model.VMerge
import com.artcraft.wordcraft.model.VertAlign
import org.xmlpull.v1.XmlSerializer
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxWriter {
    private const val REL_OFFICE_DOC = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument"
    private const val REL_CORE_PROPS = "http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties"
    private const val REL_STYLES = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles"
    private const val REL_NUMBERING = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering"
    private const val REL_HYPERLINK = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink"
    private const val REL_IMAGE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/image"
    private const val REL_HEADER = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/header"
    private const val REL_FOOTER = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer"

    private data class RelEntry(
        val id: String,
        val type: String,
        val target: String,
        val external: Boolean = false
    )

    fun write(doc: Document, output: OutputStream) {
        val rels = mutableListOf<RelEntry>()
        var nextRelId = 1
        fun allocRelId(): String = "rId${nextRelId++}"

        rels.add(RelEntry(allocRelId(), REL_STYLES, "styles.xml"))
        rels.add(RelEntry(allocRelId(), REL_NUMBERING, "numbering.xml"))

        val headerRelId = if (!doc.header.isEmpty()) {
            allocRelId().also { rels.add(RelEntry(it, REL_HEADER, "header1.xml")) }
        } else null

        val footerRelId = if (!doc.footer.isEmpty()) {
            allocRelId().also { rels.add(RelEntry(it, REL_FOOTER, "footer1.xml")) }
        } else null

        val hyperlinkRelIds = LinkedHashMap<String, String>()
        val mediaRelIds = LinkedHashMap<String, String>()

        fun ensureHyperlinkRel(url: String): String =
            hyperlinkRelIds.getOrPut(url) {
                allocRelId().also { rels.add(RelEntry(it, REL_HYPERLINK, url, external = true)) }
            }

        fun ensureImageRel(mediaKey: String): String =
            mediaRelIds.getOrPut(mediaKey) {
                val target = mediaKey.removePrefix("word/")
                allocRelId().also { rels.add(RelEntry(it, REL_IMAGE, target)) }
            }

        val docBytes = writeXmlBytes { s ->
            writeDocumentXml(s, doc, headerRelId, footerRelId, ::ensureHyperlinkRel, ::ensureImageRel)
        }
        val stylesBytes = writeXmlBytes { s -> writeStylesXml(s, doc) }
        val numberingBytes = writeXmlBytes { s -> writeNumberingXml(s, doc) }
        val docRelsBytes = writeXmlBytes { s -> writeRelsXml(s, rels) }
        val rootRelsBytes = writeXmlBytes { s ->
            writeRelsXml(
                s,
                listOf(
                    RelEntry("rId1", REL_OFFICE_DOC, "word/document.xml"),
                    RelEntry("rId2", REL_CORE_PROPS, "docProps/core.xml")
                )
            )
        }
        val coreBytes = writeXmlBytes { s -> writeCorePropsXml(s, doc) }
        val headerBytes = if (headerRelId != null) writeXmlBytes { s -> writeHeaderFooterXml(s, "hdr", doc.header) } else null
        val footerBytes = if (footerRelId != null) writeXmlBytes { s -> writeHeaderFooterXml(s, "ftr", doc.footer) } else null
        val contentTypesBytes = writeXmlBytes { s ->
            writeContentTypesXml(s, doc, headerRelId != null, footerRelId != null)
        }

        val writtenNames = HashSet<String>()
        ZipOutputStream(output).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                if (writtenNames.add(name)) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
            put("[Content_Types].xml", contentTypesBytes)
            put("_rels/.rels", rootRelsBytes)
            put("word/_rels/document.xml.rels", docRelsBytes)
            put("word/document.xml", docBytes)
            put("word/styles.xml", stylesBytes)
            put("word/numbering.xml", numberingBytes)
            put("docProps/core.xml", coreBytes)
            if (headerBytes != null) put("word/header1.xml", headerBytes)
            if (footerBytes != null) put("word/footer1.xml", footerBytes)
            for ((mediaKey, bytes) in doc.media) {
                put(mediaKey, bytes)
            }
            for ((partName, bytes) in doc.passthrough) {
                put(partName, bytes)
            }
        }
    }

    private inline fun writeXmlBytes(block: (XmlSerializer) -> Unit): ByteArray {
        val out = ByteArrayOutputStream()
        val s = XmlUtils.newSerializer(out)
        block(s)
        s.endDocument()
        s.flush()
        return out.toByteArray()
    }

    private fun writeContentTypesXml(
        s: XmlSerializer,
        doc: Document,
        hasHeader: Boolean,
        hasFooter: Boolean
    ) {
        s.setPrefix("", XmlUtils.NS_CONTENT_TYPES)
        s.startTag(XmlUtils.NS_CONTENT_TYPES, "Types")

        fun defaultType(ext: String, ct: String) {
            s.startTag(XmlUtils.NS_CONTENT_TYPES, "Default")
            s.attribute(null, "Extension", ext)
            s.attribute(null, "ContentType", ct)
            s.endTag(XmlUtils.NS_CONTENT_TYPES, "Default")
        }

        fun overrideType(part: String, ct: String) {
            s.startTag(XmlUtils.NS_CONTENT_TYPES, "Override")
            s.attribute(null, "PartName", part)
            s.attribute(null, "ContentType", ct)
            s.endTag(XmlUtils.NS_CONTENT_TYPES, "Override")
        }

        defaultType("rels", "application/vnd.openxmlformats-package.relationships+xml")
        defaultType("xml", "application/xml")
        defaultType("png", "image/png")
        defaultType("jpg", "image/jpeg")
        defaultType("jpeg", "image/jpeg")
        defaultType("webp", "image/webp")

        overrideType("/word/document.xml", "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml")
        overrideType("/word/styles.xml", "application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml")
        overrideType("/word/numbering.xml", "application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml")
        overrideType("/docProps/core.xml", "application/vnd.openxmlformats-package.core-properties+xml")
        if (hasHeader) {
            overrideType("/word/header1.xml", "application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml")
        }
        if (hasFooter) {
            overrideType("/word/footer1.xml", "application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml")
        }

        s.endTag(XmlUtils.NS_CONTENT_TYPES, "Types")
    }

    private fun writeRelsXml(s: XmlSerializer, rels: List<RelEntry>) {
        s.setPrefix("", XmlUtils.NS_PKG_REL)
        s.startTag(XmlUtils.NS_PKG_REL, "Relationships")
        for (rel in rels) {
            s.startTag(XmlUtils.NS_PKG_REL, "Relationship")
            s.attribute(null, "Id", rel.id)
            s.attribute(null, "Type", rel.type)
            s.attribute(null, "Target", rel.target)
            if (rel.external) {
                s.attribute(null, "TargetMode", "External")
            }
            s.endTag(XmlUtils.NS_PKG_REL, "Relationship")
        }
        s.endTag(XmlUtils.NS_PKG_REL, "Relationships")
    }

    private fun writeCorePropsXml(s: XmlSerializer, doc: Document) {
        s.setPrefix("cp", XmlUtils.NS_CP)
        s.setPrefix("dc", XmlUtils.NS_DC)
        s.setPrefix("dcterms", XmlUtils.NS_DCTERMS)
        s.startTag(XmlUtils.NS_CP, "coreProperties")
        fun textTag(ns: String, tag: String, value: String) {
            if (value.isNotEmpty()) {
                s.startTag(ns, tag)
                s.text(value)
                s.endTag(ns, tag)
            }
        }
        textTag(XmlUtils.NS_DC, "title", doc.core.title)
        textTag(XmlUtils.NS_DC, "creator", doc.core.creator)
        textTag(XmlUtils.NS_DC, "subject", doc.core.subject)
        textTag(XmlUtils.NS_DC, "description", doc.core.description)
        s.endTag(XmlUtils.NS_CP, "coreProperties")
    }

    private fun writeStylesXml(s: XmlSerializer, doc: Document) {
        s.setPrefix("w", XmlUtils.NS_W)
        s.startTag(XmlUtils.NS_W, "styles")

        s.startTag(XmlUtils.NS_W, "docDefaults")
        s.startTag(XmlUtils.NS_W, "rPrDefault")
        writeCharProps(s, doc.styles.docDefaultChar)
        s.endTag(XmlUtils.NS_W, "rPrDefault")
        s.startTag(XmlUtils.NS_W, "pPrDefault")
        writeParaProps(s, doc.styles.docDefaultPara)
        s.endTag(XmlUtils.NS_W, "pPrDefault")
        s.endTag(XmlUtils.NS_W, "docDefaults")

        for (style in doc.styles.styles.values) {
            s.startTag(XmlUtils.NS_W, "style")
            s.attribute(XmlUtils.NS_W, "type", style.kind.ooxml)
            s.attribute(XmlUtils.NS_W, "styleId", style.id)
            if (style.id == "Normal") s.attribute(XmlUtils.NS_W, "default", "1")
            s.startTag(XmlUtils.NS_W, "name")
            s.attribute(XmlUtils.NS_W, "val", style.name)
            s.endTag(XmlUtils.NS_W, "name")
            style.basedOn?.let {
                s.startTag(XmlUtils.NS_W, "basedOn")
                s.attribute(XmlUtils.NS_W, "val", it)
                s.endTag(XmlUtils.NS_W, "basedOn")
            }
            style.nextStyle?.let {
                s.startTag(XmlUtils.NS_W, "next")
                s.attribute(XmlUtils.NS_W, "val", it)
                s.endTag(XmlUtils.NS_W, "next")
            }
            if (!style.paraProps.isEmpty()) writeParaProps(s, style.paraProps)
            if (!style.charProps.isEmpty()) writeCharProps(s, style.charProps)
            s.endTag(XmlUtils.NS_W, "style")
        }
        s.endTag(XmlUtils.NS_W, "styles")
    }

    private fun writeNumberingXml(s: XmlSerializer, doc: Document) {
        s.setPrefix("w", XmlUtils.NS_W)
        s.startTag(XmlUtils.NS_W, "numbering")
        for (abs in doc.numbering.abstractNums.values) {
            s.startTag(XmlUtils.NS_W, "abstractNum")
            s.attribute(XmlUtils.NS_W, "abstractNumId", abs.id.toString())
            for (lvl in abs.levels.values.sortedBy { it.ilvl }) {
                s.startTag(XmlUtils.NS_W, "lvl")
                s.attribute(XmlUtils.NS_W, "ilvl", lvl.ilvl.toString())
                s.startTag(XmlUtils.NS_W, "start")
                s.attribute(XmlUtils.NS_W, "val", lvl.start.toString())
                s.endTag(XmlUtils.NS_W, "start")
                s.startTag(XmlUtils.NS_W, "numFmt")
                s.attribute(XmlUtils.NS_W, "val", lvl.format.ooxml)
                s.endTag(XmlUtils.NS_W, "numFmt")
                s.startTag(XmlUtils.NS_W, "lvlText")
                s.attribute(XmlUtils.NS_W, "val", lvl.text)
                s.endTag(XmlUtils.NS_W, "lvlText")
                s.startTag(XmlUtils.NS_W, "pPr")
                s.startTag(XmlUtils.NS_W, "ind")
                s.attribute(XmlUtils.NS_W, "left", XmlUtils.ptToTwips(lvl.indentLeftPt).toString())
                s.attribute(XmlUtils.NS_W, "hanging", XmlUtils.ptToTwips(lvl.hangingPt).toString())
                s.endTag(XmlUtils.NS_W, "ind")
                s.endTag(XmlUtils.NS_W, "pPr")
                s.endTag(XmlUtils.NS_W, "lvl")
            }
            s.endTag(XmlUtils.NS_W, "abstractNum")
        }
        for (num in doc.numbering.nums.values) {
            s.startTag(XmlUtils.NS_W, "num")
            s.attribute(XmlUtils.NS_W, "numId", num.numId.toString())
            s.startTag(XmlUtils.NS_W, "abstractNumId")
            s.attribute(XmlUtils.NS_W, "val", num.abstractNumId.toString())
            s.endTag(XmlUtils.NS_W, "abstractNumId")
            s.endTag(XmlUtils.NS_W, "num")
        }
        s.endTag(XmlUtils.NS_W, "numbering")
    }

    private fun writeHeaderFooterXml(s: XmlSerializer, rootTag: String, hf: HeaderFooterContent) {
        s.setPrefix("w", XmlUtils.NS_W)
        s.startTag(XmlUtils.NS_W, rootTag)
        s.startTag(XmlUtils.NS_W, "p")
        s.startTag(XmlUtils.NS_W, "pPr")
        s.startTag(XmlUtils.NS_W, "jc")
        s.attribute(XmlUtils.NS_W, "val", hf.align.ooxml)
        s.endTag(XmlUtils.NS_W, "jc")
        s.endTag(XmlUtils.NS_W, "pPr")
        if (hf.text.isNotEmpty()) {
            s.startTag(XmlUtils.NS_W, "r")
            s.startTag(XmlUtils.NS_W, "t")
            s.attribute(XmlUtils.NS_XML, "space", "preserve")
            s.text(hf.text)
            s.endTag(XmlUtils.NS_W, "t")
            s.endTag(XmlUtils.NS_W, "r")
        }
        if (hf.showPageNumber) {
            if (hf.text.isNotEmpty()) {
                s.startTag(XmlUtils.NS_W, "r")
                s.startTag(XmlUtils.NS_W, "t")
                s.attribute(XmlUtils.NS_XML, "space", "preserve")
                s.text("  ")
                s.endTag(XmlUtils.NS_W, "t")
                s.endTag(XmlUtils.NS_W, "r")
            }
            s.startTag(XmlUtils.NS_W, "r")
            s.startTag(XmlUtils.NS_W, "fldChar")
            s.attribute(XmlUtils.NS_W, "fldCharType", "begin")
            s.endTag(XmlUtils.NS_W, "fldChar")
            s.endTag(XmlUtils.NS_W, "r")
            s.startTag(XmlUtils.NS_W, "r")
            s.startTag(XmlUtils.NS_W, "instrText")
            s.text(" PAGE ")
            s.endTag(XmlUtils.NS_W, "instrText")
            s.endTag(XmlUtils.NS_W, "r")
            s.startTag(XmlUtils.NS_W, "r")
            s.startTag(XmlUtils.NS_W, "fldChar")
            s.attribute(XmlUtils.NS_W, "fldCharType", "end")
            s.endTag(XmlUtils.NS_W, "fldChar")
            s.endTag(XmlUtils.NS_W, "r")
        }
        s.endTag(XmlUtils.NS_W, "p")
        s.endTag(XmlUtils.NS_W, rootTag)
    }

    private fun writeDocumentXml(
        s: XmlSerializer,
        doc: Document,
        headerRelId: String?,
        footerRelId: String?,
        ensureHyperlinkRel: (String) -> String,
        ensureImageRel: (String) -> String
    ) {
        s.setPrefix("w", XmlUtils.NS_W)
        s.setPrefix("r", XmlUtils.NS_R)
        s.setPrefix("wp", XmlUtils.NS_WP)
        s.setPrefix("a", XmlUtils.NS_A)
        s.setPrefix("pic", XmlUtils.NS_PIC)
        s.startTag(XmlUtils.NS_W, "document")
        s.startTag(XmlUtils.NS_W, "body")

        var imgDocPrId = 1
        for (block in doc.body) {
            when (block) {
                is Block.ParagraphBlock -> writeParagraph(s, block.paragraph, ensureHyperlinkRel)
                is Block.TableBlock -> writeTable(s, block.table, ensureHyperlinkRel)
                is Block.ImageBlock -> writeImageParagraph(s, block, imgDocPrId++, ensureImageRel)
                is Block.PageBreakBlock -> {
                    s.startTag(XmlUtils.NS_W, "p")
                    s.startTag(XmlUtils.NS_W, "r")
                    s.startTag(XmlUtils.NS_W, "br")
                    s.attribute(XmlUtils.NS_W, "type", "page")
                    s.endTag(XmlUtils.NS_W, "br")
                    s.endTag(XmlUtils.NS_W, "r")
                    s.endTag(XmlUtils.NS_W, "p")
                }
                is Block.HorizontalRuleBlock -> {
                    s.startTag(XmlUtils.NS_W, "p")
                    s.startTag(XmlUtils.NS_W, "pPr")
                    s.startTag(XmlUtils.NS_W, "pBdr")
                    s.startTag(XmlUtils.NS_W, "bottom")
                    s.attribute(XmlUtils.NS_W, "val", "single")
                    s.attribute(XmlUtils.NS_W, "sz", "6")
                    s.attribute(XmlUtils.NS_W, "space", "1")
                    s.attribute(XmlUtils.NS_W, "color", "CBD5E1")
                    s.endTag(XmlUtils.NS_W, "bottom")
                    s.endTag(XmlUtils.NS_W, "pBdr")
                    s.endTag(XmlUtils.NS_W, "pPr")
                    s.endTag(XmlUtils.NS_W, "p")
                }
            }
        }

        // Section properties
        s.startTag(XmlUtils.NS_W, "sectPr")
        if (headerRelId != null) {
            s.startTag(XmlUtils.NS_W, "headerReference")
            s.attribute(XmlUtils.NS_W, "type", "default")
            s.attribute(XmlUtils.NS_R, "id", headerRelId)
            s.endTag(XmlUtils.NS_W, "headerReference")
        }
        if (footerRelId != null) {
            s.startTag(XmlUtils.NS_W, "footerReference")
            s.attribute(XmlUtils.NS_W, "type", "default")
            s.attribute(XmlUtils.NS_R, "id", footerRelId)
            s.endTag(XmlUtils.NS_W, "footerReference")
        }
        s.startTag(XmlUtils.NS_W, "pgSz")
        s.attribute(XmlUtils.NS_W, "w", XmlUtils.ptToTwips(doc.section.effectiveWidthPt).toString())
        s.attribute(XmlUtils.NS_W, "h", XmlUtils.ptToTwips(doc.section.effectiveHeightPt).toString())
        if (doc.section.orientation == PageOrientation.LANDSCAPE) {
            s.attribute(XmlUtils.NS_W, "orient", "landscape")
        }
        s.endTag(XmlUtils.NS_W, "pgSz")
        s.startTag(XmlUtils.NS_W, "pgMar")
        s.attribute(XmlUtils.NS_W, "top", XmlUtils.ptToTwips(doc.section.margins.topPt).toString())
        s.attribute(XmlUtils.NS_W, "bottom", XmlUtils.ptToTwips(doc.section.margins.bottomPt).toString())
        s.attribute(XmlUtils.NS_W, "left", XmlUtils.ptToTwips(doc.section.margins.leftPt).toString())
        s.attribute(XmlUtils.NS_W, "right", XmlUtils.ptToTwips(doc.section.margins.rightPt).toString())
        s.attribute(XmlUtils.NS_W, "header", XmlUtils.ptToTwips(doc.section.margins.headerPt).toString())
        s.attribute(XmlUtils.NS_W, "footer", XmlUtils.ptToTwips(doc.section.margins.footerPt).toString())
        s.endTag(XmlUtils.NS_W, "pgMar")
        if (doc.section.columns > 1) {
            s.startTag(XmlUtils.NS_W, "cols")
            s.attribute(XmlUtils.NS_W, "num", doc.section.columns.toString())
            s.attribute(XmlUtils.NS_W, "space", XmlUtils.ptToTwips(doc.section.columnSpacePt).toString())
            s.endTag(XmlUtils.NS_W, "cols")
        }
        s.endTag(XmlUtils.NS_W, "sectPr")

        s.endTag(XmlUtils.NS_W, "body")
        s.endTag(XmlUtils.NS_W, "document")
    }

    private fun writeImageParagraph(
        s: XmlSerializer,
        img: Block.ImageBlock,
        docPrId: Int,
        ensureImageRel: (String) -> String
    ) {
        val relId = ensureImageRel(img.mediaKey)
        val cx = XmlUtils.ptToEmu(img.widthPt).toString()
        val cy = XmlUtils.ptToEmu(img.heightPt).toString()
        s.startTag(XmlUtils.NS_W, "p")
        s.startTag(XmlUtils.NS_W, "pPr")
        s.startTag(XmlUtils.NS_W, "jc")
        s.attribute(XmlUtils.NS_W, "val", img.align.ooxml)
        s.endTag(XmlUtils.NS_W, "jc")
        s.endTag(XmlUtils.NS_W, "pPr")
        s.startTag(XmlUtils.NS_W, "r")
        s.startTag(XmlUtils.NS_W, "drawing")
        s.startTag(XmlUtils.NS_WP, "inline")
        s.startTag(XmlUtils.NS_WP, "extent")
        s.attribute(null, "cx", cx)
        s.attribute(null, "cy", cy)
        s.endTag(XmlUtils.NS_WP, "extent")
        s.startTag(XmlUtils.NS_WP, "docPr")
        s.attribute(null, "id", docPrId.toString())
        s.attribute(null, "name", "Picture $docPrId")
        if (img.altText.isNotEmpty()) s.attribute(null, "descr", img.altText)
        s.endTag(XmlUtils.NS_WP, "docPr")
        s.startTag(XmlUtils.NS_A, "graphic")
        s.startTag(XmlUtils.NS_A, "graphicData")
        s.attribute(null, "uri", XmlUtils.NS_PIC)
        s.startTag(XmlUtils.NS_PIC, "pic")
        s.startTag(XmlUtils.NS_PIC, "blipFill")
        s.startTag(XmlUtils.NS_A, "blip")
        s.attribute(XmlUtils.NS_R, "embed", relId)
        s.endTag(XmlUtils.NS_A, "blip")
        s.endTag(XmlUtils.NS_PIC, "blipFill")
        s.startTag(XmlUtils.NS_PIC, "spPr")
        s.startTag(XmlUtils.NS_A, "xfrm")
        s.startTag(XmlUtils.NS_A, "ext")
        s.attribute(null, "cx", cx)
        s.attribute(null, "cy", cy)
        s.endTag(XmlUtils.NS_A, "ext")
        s.endTag(XmlUtils.NS_A, "xfrm")
        s.endTag(XmlUtils.NS_PIC, "spPr")
        s.endTag(XmlUtils.NS_PIC, "pic")
        s.endTag(XmlUtils.NS_A, "graphicData")
        s.endTag(XmlUtils.NS_A, "graphic")
        s.endTag(XmlUtils.NS_WP, "inline")
        s.endTag(XmlUtils.NS_W, "drawing")
        s.endTag(XmlUtils.NS_W, "r")
        s.endTag(XmlUtils.NS_W, "p")
    }

    private fun writeParagraph(
        s: XmlSerializer,
        p: Paragraph,
        ensureHyperlinkRel: (String) -> String
    ) {
        s.startTag(XmlUtils.NS_W, "p")
        if (!p.props.isEmpty()) writeParaProps(s, p.props)
        for (run in p.runs) {
            if (run.text.isEmpty() && p.runs.size > 1) continue
            val url = run.hyperlinkUrl
            if (!url.isNullOrBlank()) {
                val rId = ensureHyperlinkRel(url)
                s.startTag(XmlUtils.NS_W, "hyperlink")
                s.attribute(XmlUtils.NS_R, "id", rId)
                writeRun(s, run.text, run.props)
                s.endTag(XmlUtils.NS_W, "hyperlink")
            } else {
                writeRun(s, run.text, run.props)
            }
        }
        s.endTag(XmlUtils.NS_W, "p")
    }

    private fun writeRun(s: XmlSerializer, text: String, props: CharProps) {
        s.startTag(XmlUtils.NS_W, "r")
        if (!props.isEmpty()) writeCharProps(s, props)
        var i = 0
        val buf = StringBuilder()
        fun flushText() {
            if (buf.isNotEmpty()) {
                s.startTag(XmlUtils.NS_W, "t")
                s.attribute(XmlUtils.NS_XML, "space", "preserve")
                s.text(buf.toString())
                s.endTag(XmlUtils.NS_W, "t")
                buf.setLength(0)
            }
        }
        while (i < text.length) {
            when (val ch = text[i]) {
                '	' -> {
                    flushText()
                    s.startTag(XmlUtils.NS_W, "tab")
                    s.endTag(XmlUtils.NS_W, "tab")
                }
                '\n' -> {
                    flushText()
                    s.startTag(XmlUtils.NS_W, "br")
                    s.endTag(XmlUtils.NS_W, "br")
                }
                else -> buf.append(ch)
            }
            i++
        }
        flushText()
        s.endTag(XmlUtils.NS_W, "r")
    }

    private fun writeParaProps(s: XmlSerializer, p: ParaProps) {
        s.startTag(XmlUtils.NS_W, "pPr")
        p.styleId?.let {
            s.startTag(XmlUtils.NS_W, "pStyle")
            s.attribute(XmlUtils.NS_W, "val", it)
            s.endTag(XmlUtils.NS_W, "pStyle")
        }
        p.keepNext?.let {
            s.startTag(XmlUtils.NS_W, "keepNext")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "keepNext")
        }
        p.keepLines?.let {
            s.startTag(XmlUtils.NS_W, "keepLines")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "keepLines")
        }
        p.pageBreakBefore?.let {
            s.startTag(XmlUtils.NS_W, "pageBreakBefore")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "pageBreakBefore")
        }
        p.numbering?.let { num ->
            s.startTag(XmlUtils.NS_W, "numPr")
            s.startTag(XmlUtils.NS_W, "ilvl")
            s.attribute(XmlUtils.NS_W, "val", num.level.toString())
            s.endTag(XmlUtils.NS_W, "ilvl")
            s.startTag(XmlUtils.NS_W, "numId")
            s.attribute(XmlUtils.NS_W, "val", num.numId.toString())
            s.endTag(XmlUtils.NS_W, "numId")
            s.endTag(XmlUtils.NS_W, "numPr")
        }
        p.borders?.let { if (!it.isEmpty()) writeBorders(s, "pBdr", it) }
        p.shadingRgb?.let { rgb ->
            s.startTag(XmlUtils.NS_W, "shd")
            s.attribute(XmlUtils.NS_W, "val", "clear")
            s.attribute(XmlUtils.NS_W, "fill", XmlUtils.formatHexRgb(rgb))
            s.endTag(XmlUtils.NS_W, "shd")
        }
        p.tabs?.let { tabs ->
            if (tabs.isNotEmpty()) {
                s.startTag(XmlUtils.NS_W, "tabs")
                for (tab in tabs) {
                    s.startTag(XmlUtils.NS_W, "tab")
                    s.attribute(XmlUtils.NS_W, "val", tab.align.ooxml)
                    s.attribute(XmlUtils.NS_W, "pos", XmlUtils.ptToTwips(tab.positionPt).toString())
                    tab.leader?.let { s.attribute(XmlUtils.NS_W, "leader", it) }
                    s.endTag(XmlUtils.NS_W, "tab")
                }
                s.endTag(XmlUtils.NS_W, "tabs")
            }
        }
        if (p.spaceBeforePt != null || p.spaceAfterPt != null || p.lineSpacing != null) {
            s.startTag(XmlUtils.NS_W, "spacing")
            p.spaceBeforePt?.let { s.attribute(XmlUtils.NS_W, "before", XmlUtils.ptToTwips(it).toString()) }
            p.spaceAfterPt?.let { s.attribute(XmlUtils.NS_W, "after", XmlUtils.ptToTwips(it).toString()) }
            p.lineSpacing?.let { ls ->
                val lineVal = if (ls.rule == LineSpacingRule.AUTO) kotlin.math.round(ls.value * 240f).toInt()
                else XmlUtils.ptToTwips(ls.value)
                s.attribute(XmlUtils.NS_W, "line", lineVal.toString())
                s.attribute(XmlUtils.NS_W, "lineRule", ls.rule.ooxml)
            }
            s.endTag(XmlUtils.NS_W, "spacing")
        }
        if (p.indentLeftPt != null || p.indentRightPt != null || p.indentFirstPt != null) {
            s.startTag(XmlUtils.NS_W, "ind")
            p.indentLeftPt?.let { s.attribute(XmlUtils.NS_W, "left", XmlUtils.ptToTwips(it).toString()) }
            p.indentRightPt?.let { s.attribute(XmlUtils.NS_W, "right", XmlUtils.ptToTwips(it).toString()) }
            p.indentFirstPt?.let {
                if (it >= 0f) s.attribute(XmlUtils.NS_W, "firstLine", XmlUtils.ptToTwips(it).toString())
                else s.attribute(XmlUtils.NS_W, "hanging", XmlUtils.ptToTwips(-it).toString())
            }
            s.endTag(XmlUtils.NS_W, "ind")
        }
        p.align?.let {
            s.startTag(XmlUtils.NS_W, "jc")
            s.attribute(XmlUtils.NS_W, "val", it.ooxml)
            s.endTag(XmlUtils.NS_W, "jc")
        }
        p.outlineLevel?.let {
            s.startTag(XmlUtils.NS_W, "outlineLvl")
            s.attribute(XmlUtils.NS_W, "val", it.toString())
            s.endTag(XmlUtils.NS_W, "outlineLvl")
        }
        p.rtl?.let {
            s.startTag(XmlUtils.NS_W, "bidi")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "bidi")
        }
        s.endTag(XmlUtils.NS_W, "pPr")
    }

    private fun writeCharProps(s: XmlSerializer, c: CharProps) {
        s.startTag(XmlUtils.NS_W, "rPr")
        c.styleId?.let {
            s.startTag(XmlUtils.NS_W, "rStyle")
            s.attribute(XmlUtils.NS_W, "val", it)
            s.endTag(XmlUtils.NS_W, "rStyle")
        }
        c.font?.let {
            s.startTag(XmlUtils.NS_W, "rFonts")
            s.attribute(XmlUtils.NS_W, "ascii", it)
            s.attribute(XmlUtils.NS_W, "hAnsi", it)
            s.endTag(XmlUtils.NS_W, "rFonts")
        }
        c.bold?.let {
            s.startTag(XmlUtils.NS_W, "b")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "b")
        }
        c.italic?.let {
            s.startTag(XmlUtils.NS_W, "i")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "i")
        }
        c.allCaps?.let {
            s.startTag(XmlUtils.NS_W, "caps")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "caps")
        }
        c.smallCaps?.let {
            s.startTag(XmlUtils.NS_W, "smallCaps")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "smallCaps")
        }
        c.strike?.let {
            s.startTag(XmlUtils.NS_W, "strike")
            s.attribute(XmlUtils.NS_W, "val", if (it) "1" else "0")
            s.endTag(XmlUtils.NS_W, "strike")
        }
        c.colorRgb?.let {
            s.startTag(XmlUtils.NS_W, "color")
            s.attribute(XmlUtils.NS_W, "val", XmlUtils.formatHexRgb(it))
            s.endTag(XmlUtils.NS_W, "color")
        }
        c.sizePt?.let {
            s.startTag(XmlUtils.NS_W, "sz")
            s.attribute(XmlUtils.NS_W, "val", kotlin.math.round(it * 2f).toInt().toString())
            s.endTag(XmlUtils.NS_W, "sz")
        }
        c.highlight?.let {
            if (it != HighlightColor.NONE) {
                s.startTag(XmlUtils.NS_W, "highlight")
                s.attribute(XmlUtils.NS_W, "val", it.ooxml)
                s.endTag(XmlUtils.NS_W, "highlight")
            }
        }
        c.underline?.let {
            s.startTag(XmlUtils.NS_W, "u")
            s.attribute(XmlUtils.NS_W, "val", it.ooxml)
            s.endTag(XmlUtils.NS_W, "u")
        }
        c.shadingRgb?.let {
            s.startTag(XmlUtils.NS_W, "shd")
            s.attribute(XmlUtils.NS_W, "val", "clear")
            s.attribute(XmlUtils.NS_W, "fill", XmlUtils.formatHexRgb(it))
            s.endTag(XmlUtils.NS_W, "shd")
        }
        c.vertAlign?.let {
            if (it != VertAlign.BASELINE) {
                s.startTag(XmlUtils.NS_W, "vertAlign")
                s.attribute(XmlUtils.NS_W, "val", it.ooxml)
                s.endTag(XmlUtils.NS_W, "vertAlign")
            }
        }
        s.endTag(XmlUtils.NS_W, "rPr")
    }

    private fun writeBorders(s: XmlSerializer, tag: String, b: Borders) {
        s.startTag(XmlUtils.NS_W, tag)
        fun side(name: String, spec: com.artcraft.wordcraft.model.BorderSpec?) {
            if (spec != null) {
                s.startTag(XmlUtils.NS_W, name)
                s.attribute(XmlUtils.NS_W, "val", spec.style)
                s.attribute(XmlUtils.NS_W, "sz", spec.sizeEighthsPt.toString())
                s.attribute(XmlUtils.NS_W, "space", "1")
                s.attribute(XmlUtils.NS_W, "color", XmlUtils.formatHexRgb(spec.colorRgb))
                s.endTag(XmlUtils.NS_W, name)
            }
        }
        side("top", b.top)
        side("left", b.left)
        side("bottom", b.bottom)
        side("right", b.right)
        s.endTag(XmlUtils.NS_W, tag)
    }

    private fun writeTable(
        s: XmlSerializer,
        table: Table,
        ensureHyperlinkRel: (String) -> String
    ) {
        s.startTag(XmlUtils.NS_W, "tbl")
        s.startTag(XmlUtils.NS_W, "tblPr")
        table.props.styleId?.let {
            s.startTag(XmlUtils.NS_W, "tblStyle")
            s.attribute(XmlUtils.NS_W, "val", it)
            s.endTag(XmlUtils.NS_W, "tblStyle")
        }
        s.startTag(XmlUtils.NS_W, "jc")
        s.attribute(XmlUtils.NS_W, "val", table.props.align.ooxml)
        s.endTag(XmlUtils.NS_W, "jc")
        writeBorders(s, "tblBorders", table.props.borders)
        s.endTag(XmlUtils.NS_W, "tblPr")

        s.startTag(XmlUtils.NS_W, "tblGrid")
        for (w in table.columnWidthsPt) {
            s.startTag(XmlUtils.NS_W, "gridCol")
            s.attribute(XmlUtils.NS_W, "w", XmlUtils.ptToTwips(w).toString())
            s.endTag(XmlUtils.NS_W, "gridCol")
        }
        s.endTag(XmlUtils.NS_W, "tblGrid")

        for (row in table.rows) {
            s.startTag(XmlUtils.NS_W, "tr")
            if (row.props.isHeader) {
                s.startTag(XmlUtils.NS_W, "trPr")
                s.startTag(XmlUtils.NS_W, "tblHeader")
                s.endTag(XmlUtils.NS_W, "tblHeader")
                s.endTag(XmlUtils.NS_W, "trPr")
            }
            for (cell in row.cells) {
                s.startTag(XmlUtils.NS_W, "tc")
                s.startTag(XmlUtils.NS_W, "tcPr")
                if (cell.props.colSpan > 1) {
                    s.startTag(XmlUtils.NS_W, "gridSpan")
                    s.attribute(XmlUtils.NS_W, "val", cell.props.colSpan.toString())
                    s.endTag(XmlUtils.NS_W, "gridSpan")
                }
                if (cell.props.vMerge != VMerge.NONE) {
                    s.startTag(XmlUtils.NS_W, "vMerge")
                    if (cell.props.vMerge == VMerge.RESTART) {
                        s.attribute(XmlUtils.NS_W, "val", "restart")
                    }
                    s.endTag(XmlUtils.NS_W, "vMerge")
                }
                cell.props.shadingRgb?.let {
                    s.startTag(XmlUtils.NS_W, "shd")
                    s.attribute(XmlUtils.NS_W, "val", "clear")
                    s.attribute(XmlUtils.NS_W, "fill", XmlUtils.formatHexRgb(it))
                    s.endTag(XmlUtils.NS_W, "shd")
                }
                s.startTag(XmlUtils.NS_W, "vAlign")
                s.attribute(XmlUtils.NS_W, "val", cell.props.vAlign.ooxml)
                s.endTag(XmlUtils.NS_W, "vAlign")
                s.endTag(XmlUtils.NS_W, "tcPr")
                for (p in cell.paragraphs) {
                    writeParagraph(s, p, ensureHyperlinkRel)
                }
                s.endTag(XmlUtils.NS_W, "tc")
            }
            s.endTag(XmlUtils.NS_W, "tr")
        }
        s.endTag(XmlUtils.NS_W, "tbl")
    }
}
