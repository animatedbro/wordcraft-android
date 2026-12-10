package com.artcraft.wordcraft.docx

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import org.xmlpull.v1.XmlSerializer
import java.io.InputStream
import java.io.OutputStream

object XmlUtils {
    const val NS_W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    const val NS_R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    const val NS_WP = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
    const val NS_A = "http://schemas.openxmlformats.org/drawingml/2006/main"
    const val NS_PIC = "http://schemas.openxmlformats.org/drawingml/2006/picture"
    const val NS_PKG_REL = "http://schemas.openxmlformats.org/package/2006/relationships"
    const val NS_CONTENT_TYPES = "http://schemas.openxmlformats.org/package/2006/content-types"
    const val NS_CP = "http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
    const val NS_DC = "http://purl.org/dc/elements/1.1/"
    const val NS_DCTERMS = "http://purl.org/dc/terms/"
    const val NS_XML = "http://www.w3.org/XML/1998/namespace"

    private val parserFactory: XmlPullParserFactory by lazy {
        XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = true
        }
    }

    fun newParser(input: InputStream): XmlPullParser =
        parserFactory.newPullParser().apply {
            setInput(input, "UTF-8")
        }

    fun newSerializer(output: OutputStream): XmlSerializer =
        parserFactory.newSerializer().apply {
            setOutput(output, "UTF-8")
            startDocument("UTF-8", true)
        }

    fun attr(parser: XmlPullParser, localName: String): String? {
        for (i in 0 until parser.attributeCount) {
            if (parser.getAttributeName(i) == localName) {
                return parser.getAttributeValue(i)
            }
        }
        return null
    }

    fun parseMeasurePt(raw: String?, defaultTwipsDivisor: Float = 20f): Float? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()
        return when {
            s.endsWith("pt", ignoreCase = true) -> s.dropLast(2).toFloatOrNull()
            s.endsWith("in", ignoreCase = true) -> s.dropLast(2).toFloatOrNull()?.times(72f)
            s.endsWith("cm", ignoreCase = true) -> s.dropLast(2).toFloatOrNull()?.times(72f / 2.54f)
            s.endsWith("mm", ignoreCase = true) -> s.dropLast(2).toFloatOrNull()?.times(72f / 25.4f)
            else -> s.toFloatOrNull()?.div(defaultTwipsDivisor)
        }
    }

    fun parseHexRgb(raw: String?): Int? {
        if (raw.isNullOrBlank() || raw.equals("auto", ignoreCase = true)) return null
        val clean = raw.trim().removePrefix("#")
        if (clean.length != 6) return null
        return clean.toIntOrNull(16)
    }

    fun formatHexRgb(rgb: Int): String =
        "%06X".format(rgb and 0xFFFFFF)

    fun parseOnOff(parser: XmlPullParser): Boolean {
        val valAttr = attr(parser, "val") ?: return true
        return when (valAttr.lowercase()) {
            "0", "false", "off" -> false
            else -> true
        }
    }

    fun ptToTwips(pt: Float): Int = kotlin.math.round(pt * 20f).toInt()

    fun ptToEmu(pt: Float): Long = kotlin.math.round(pt * 12700.0).toLong()

    fun emuToPt(emu: Long): Float = (emu / 12700.0).toFloat()

    fun skipElement(parser: XmlPullParser) {
        if (parser.eventType != XmlPullParser.START_TAG) return
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }
}
