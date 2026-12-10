package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

@Immutable
data class CoreProps(
    val title: String = "",
    val creator: String = "",
    val subject: String = "",
    val description: String = "",
    val createdIso: String? = null,
    val modifiedIso: String? = null
)

@Immutable
data class DocumentSettings(
    val defaultTabStopPt: Float = 36f,
    val spellCheckEnabled: Boolean = true
)

@Immutable
data class Document(
    val body: List<Block> = listOf(Block.ParagraphBlock()),
    val section: SectionProps = SectionProps(),
    val styles: StyleSheet = StyleSheet.builtin(),
    val numbering: Numbering = Numbering.defaultNumbering(),
    val header: HeaderFooterContent = HeaderFooterContent(),
    val footer: HeaderFooterContent = HeaderFooterContent(),
    val core: CoreProps = CoreProps(),
    val settings: DocumentSettings = DocumentSettings(),
    val media: Map<String, ByteArray> = emptyMap(),
    val passthrough: Map<String, ByteArray> = emptyMap()
) {
    fun ensureNonEmpty(): Document =
        if (body.isEmpty()) copy(body = listOf(Block.ParagraphBlock())) else this

    fun nextMediaKey(extension: String = "png"): String {
        var idx = media.size + 1
        while (media.containsKey("word/media/image$idx.$extension")) {
            idx++
        }
        return "word/media/image$idx.$extension"
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Document) return false
        if (body != other.body) return false
        if (section != other.section) return false
        if (styles != other.styles) return false
        if (numbering != other.numbering) return false
        if (header != other.header) return false
        if (footer != other.footer) return false
        if (core != other.core) return false
        if (settings != other.settings) return false
        if (media.keys != other.media.keys) return false
        for ((k, v) in media) {
            if (!v.contentEquals(other.media[k])) return false
        }
        if (passthrough.keys != other.passthrough.keys) return false
        for ((k, v) in passthrough) {
            if (!v.contentEquals(other.passthrough[k])) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var result = body.hashCode()
        result = 31 * result + section.hashCode()
        result = 31 * result + styles.hashCode()
        result = 31 * result + numbering.hashCode()
        result = 31 * result + header.hashCode()
        result = 31 * result + footer.hashCode()
        result = 31 * result + core.hashCode()
        return result
    }

    companion object {
        fun fromPlainText(text: String, defaultFont: String = "Calibri", defaultSizePt: Float = 11f): Document {
            val lines = text.replace("\r\n", "\n").split('\n')
            val blocks = lines.map { line ->
                Block.ParagraphBlock(
                    paragraph = Paragraph.of(line, CharProps(font = defaultFont, sizePt = defaultSizePt))
                )
            }
            return Document(body = blocks).ensureNonEmpty()
        }
    }
}
