package com.artcraft.wordcraft.docx

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlSerializer
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.io.Reader
import java.io.Writer
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure-JVM + Android implementation of [XmlSerializer] so DOCX writing works identically
 * on Android devices and in local JVM unit tests without Android stub mocks.
 */
internal class PureXmlSerializer : XmlSerializer {
    private var writer: Writer? = null
    private val nsToPrefix = LinkedHashMap<String, String>()
    private val pendingPrefixes = mutableListOf<Pair<String, String>>()
    private val tagStack = ArrayDeque<Pair<String?, String>>()
    private var openTag = false

    init {
        nsToPrefix[XmlUtils.NS_XML] = "xml"
    }

    override fun setFeature(name: String, state: Boolean) = Unit
    override fun getFeature(name: String): Boolean = false
    override fun setProperty(name: String, value: Any?) = Unit
    override fun getProperty(name: String): Any? = null

    override fun setOutput(os: OutputStream, encoding: String?) {
        writer = OutputStreamWriter(os, encoding ?: "UTF-8")
    }

    override fun setOutput(writer: Writer) {
        this.writer = writer
    }

    override fun startDocument(encoding: String?, standalone: Boolean?) {
        val enc = encoding ?: "UTF-8"
        val sa = if (standalone != null) " standalone=\"${if (standalone) "yes" else "no"}\"" else ""
        writer?.write("<?xml version=\"1.0\" encoding=\"$enc\"$sa?>")
    }

    override fun endDocument() {
        while (tagStack.isNotEmpty()) {
            val (ns, name) = tagStack.last()
            endTag(ns, name)
        }
        writer?.flush()
    }

    override fun setPrefix(prefix: String?, namespace: String?) {
        val p = prefix ?: ""
        val ns = namespace ?: ""
        nsToPrefix[ns] = p
        pendingPrefixes.add(p to ns)
    }

    override fun getPrefix(namespace: String?, generatePrefix: Boolean): String? =
        if (namespace == null) null else nsToPrefix[namespace]

    override fun getDepth(): Int = tagStack.size
    override fun getNamespace(): String? = tagStack.lastOrNull()?.first
    override fun getName(): String? = tagStack.lastOrNull()?.second

    private fun qualify(namespace: String?, name: String): String {
        if (namespace.isNullOrEmpty()) return name
        val prefix = nsToPrefix[namespace]
        return if (prefix.isNullOrEmpty()) name else "$prefix:$name"
    }

    private fun closeStartTagIfOpen() {
        if (openTag) {
            writer?.write(">")
            openTag = false
        }
    }

    override fun startTag(namespace: String?, name: String): XmlSerializer {
        closeStartTagIfOpen()
        val qualified = qualify(namespace, name)
        writer?.write("<$qualified")
        if (pendingPrefixes.isNotEmpty()) {
            for ((p, ns) in pendingPrefixes) {
                if (p.isEmpty()) {
                    writer?.write(" xmlns=\"${escapeAttr(ns)}\"")
                } else {
                    writer?.write(" xmlns:$p=\"${escapeAttr(ns)}\"")
                }
            }
            pendingPrefixes.clear()
        }
        tagStack.addLast(namespace to name)
        openTag = true
        return this
    }

    override fun attribute(namespace: String?, name: String, value: String): XmlSerializer {
        val qualified = qualify(namespace, name)
        writer?.write(" $qualified=\"${escapeAttr(value)}\"")
        return this
    }

    override fun endTag(namespace: String?, name: String): XmlSerializer {
        if (tagStack.isNotEmpty()) tagStack.removeLast()
        if (openTag) {
            writer?.write("/>")
            openTag = false
        } else {
            writer?.write("</${qualify(namespace, name)}>")
        }
        return this
    }

    override fun text(text: String?): XmlSerializer {
        if (text == null) return this
        closeStartTagIfOpen()
        writer?.write(escapeText(text))
        return this
    }

    override fun text(buf: CharArray, start: Int, len: Int): XmlSerializer =
        text(String(buf, start, len))

    override fun cdsect(text: String?) {
        if (text == null) return
        closeStartTagIfOpen()
        writer?.write("<![CDATA[$text]]>")
    }

    override fun entityRef(text: String?) {
        if (text == null) return
        closeStartTagIfOpen()
        writer?.write("&$text;")
    }

    override fun processingInstruction(text: String?) {
        if (text == null) return
        closeStartTagIfOpen()
        writer?.write("<?$text?>")
    }

    override fun comment(text: String?) {
        if (text == null) return
        closeStartTagIfOpen()
        writer?.write("<!--$text-->")
    }

    override fun docdecl(text: String?) {
        if (text == null) return
        writer?.write("<!DOCTYPE $text>")
    }

    override fun ignorableWhitespace(text: String?) {
        text(text)
    }

    override fun flush() {
        writer?.flush()
    }

    private fun escapeText(s: String): String = buildString(s.length) {
        for (c in s) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                else -> append(c)
            }
        }
    }

    private fun escapeAttr(s: String): String = buildString(s.length) {
        for (c in s) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\n' -> append("&#10;")
                '\r' -> append("&#13;")
                '\t' -> append("&#9;")
                else -> append(c)
            }
        }
    }
}

/**
 * Pure-JVM + Android [XmlPullParser] backed by standard `javax.xml.parsers.DocumentBuilderFactory`.
 */
internal class DomXmlPullParser : XmlPullParser {
    private data class Attr(
        val namespace: String,
        val name: String,
        val prefix: String?,
        val value: String
    )

    private sealed class Event {
        data object StartDocument : Event()
        data class StartTag(val ns: String, val name: String, val prefix: String?, val attrs: List<Attr>, val depth: Int) : Event()
        data class Text(val text: String, val depth: Int) : Event()
        data class EndTag(val ns: String, val name: String, val prefix: String?, val depth: Int) : Event()
        data object EndDocument : Event()
    }

    private var events: List<Event> = listOf(Event.StartDocument, Event.EndDocument)
    private var cursor = 0

    override fun setFeature(name: String, state: Boolean) = Unit
    override fun getFeature(name: String): Boolean = false
    override fun setProperty(name: String, value: Any?) = Unit
    override fun getProperty(name: String): Any? = null

    override fun setInput(reader: Reader) {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val doc = factory.newDocumentBuilder().parse(org.xml.sax.InputSource(reader))
        buildEvents(doc)
    }

    override fun setInput(inputStream: InputStream, inputEncoding: String?) {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val doc = factory.newDocumentBuilder().parse(inputStream)
        buildEvents(doc)
    }

    private fun buildEvents(doc: org.w3c.dom.Document) {
        val out = mutableListOf<Event>()
        out.add(Event.StartDocument)
        doc.documentElement?.let { appendNode(it, 1, out) }
        out.add(Event.EndDocument)
        events = out
        cursor = 0
    }

    private fun appendNode(node: Node, depth: Int, out: MutableList<Event>) {
        when (node.nodeType) {
            Node.ELEMENT_NODE -> {
                val el = node as Element
                val localName = el.localName ?: el.nodeName.substringAfter(':')
                val ns = el.namespaceURI ?: ""
                val attrs = mutableListOf<Attr>()
                val map = el.attributes
                for (i in 0 until map.length) {
                    val a = map.item(i)
                    val aNodeName = a.nodeName ?: ""
                    if (aNodeName == "xmlns" || aNodeName.startsWith("xmlns:")) continue
                    val aLocal = a.localName ?: aNodeName.substringAfter(':')
                    attrs.add(Attr(a.namespaceURI ?: "", aLocal, a.prefix, a.nodeValue ?: ""))
                }
                out.add(Event.StartTag(ns, localName, el.prefix, attrs, depth))
                val children = el.childNodes
                for (i in 0 until children.length) {
                    appendNode(children.item(i), depth + 1, out)
                }
                out.add(Event.EndTag(ns, localName, el.prefix, depth))
            }
            Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                val v = node.nodeValue ?: ""
                if (v.isNotEmpty()) {
                    out.add(Event.Text(v, depth))
                }
            }
        }
    }

    private fun current(): Event = events.getOrElse(cursor) { Event.EndDocument }

    override fun getInputEncoding(): String? = "UTF-8"
    override fun defineEntityReplacementText(entityName: String, replacementText: String) = Unit
    override fun getNamespaceCount(depth: Int): Int = 0
    override fun getNamespacePrefix(pos: Int): String? = null
    override fun getNamespaceUri(pos: Int): String? = null
    override fun getNamespace(prefix: String?): String? = null

    override fun getDepth(): Int = when (val e = current()) {
        is Event.StartTag -> e.depth
        is Event.Text -> e.depth
        is Event.EndTag -> e.depth
        else -> 0
    }

    override fun getPositionDescription(): String = "event=$cursor"
    override fun getLineNumber(): Int = -1
    override fun getColumnNumber(): Int = -1
    override fun isWhitespace(): Boolean = (current() as? Event.Text)?.text?.isBlank() == true
    override fun getText(): String? = (current() as? Event.Text)?.text

    override fun getTextCharacters(holderForStartAndLength: IntArray?): CharArray? {
        val t = getText() ?: return null
        if (holderForStartAndLength != null && holderForStartAndLength.size >= 2) {
            holderForStartAndLength[0] = 0
            holderForStartAndLength[1] = t.length
        }
        return t.toCharArray()
    }

    override fun getNamespace(): String = when (val e = current()) {
        is Event.StartTag -> e.ns
        is Event.EndTag -> e.ns
        else -> ""
    }

    override fun getName(): String? = when (val e = current()) {
        is Event.StartTag -> e.name
        is Event.EndTag -> e.name
        else -> null
    }

    override fun getPrefix(): String? = when (val e = current()) {
        is Event.StartTag -> e.prefix
        is Event.EndTag -> e.prefix
        else -> null
    }

    override fun isEmptyElementTag(): Boolean = false

    override fun getAttributeCount(): Int = (current() as? Event.StartTag)?.attrs?.size ?: -1
    override fun getAttributeNamespace(index: Int): String = (current() as? Event.StartTag)?.attrs?.getOrNull(index)?.namespace ?: ""
    override fun getAttributeName(index: Int): String? = (current() as? Event.StartTag)?.attrs?.getOrNull(index)?.name
    override fun getAttributePrefix(index: Int): String? = (current() as? Event.StartTag)?.attrs?.getOrNull(index)?.prefix
    override fun getAttributeType(index: Int): String = "CDATA"
    override fun isAttributeDefault(index: Int): Boolean = false
    override fun getAttributeValue(index: Int): String? = (current() as? Event.StartTag)?.attrs?.getOrNull(index)?.value

    override fun getAttributeValue(namespace: String?, name: String): String? {
        val attrs = (current() as? Event.StartTag)?.attrs ?: return null
        return attrs.firstOrNull { a ->
            a.name == name && (namespace == null || a.namespace == namespace)
        }?.value
    }

    override fun getEventType(): Int = when (current()) {
        Event.StartDocument -> XmlPullParser.START_DOCUMENT
        is Event.StartTag -> XmlPullParser.START_TAG
        is Event.Text -> XmlPullParser.TEXT
        is Event.EndTag -> XmlPullParser.END_TAG
        Event.EndDocument -> XmlPullParser.END_DOCUMENT
    }

    override fun next(): Int {
        if (cursor < events.lastIndex) cursor++
        return eventType
    }

    override fun nextToken(): Int = next()

    override fun require(type: Int, namespace: String?, name: String?) {
        if (eventType != type || (namespace != null && namespace != getNamespace()) || (name != null && name != getName())) {
            throw XmlPullParserException("Expected event $type")
        }
    }

    override fun nextText(): String {
        if (eventType != XmlPullParser.START_TAG) throw XmlPullParserException("Must be on START_TAG")
        val ev = next()
        return if (ev == XmlPullParser.TEXT) {
            val res = text ?: ""
            next()
            res
        } else ""
    }

    override fun nextTag(): Int {
        var ev = next()
        if (ev == XmlPullParser.TEXT && isWhitespace) ev = next()
        if (ev != XmlPullParser.START_TAG && ev != XmlPullParser.END_TAG) {
            throw XmlPullParserException("Expected start or end tag")
        }
        return ev
    }
}
