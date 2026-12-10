package com.artcraft.wordcraft.editor

import androidx.compose.runtime.Immutable

import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document

@Immutable
data class SearchMatch(
    val blockIndex: Int,
    val startOffset: Int,
    val endOffset: Int
)

object FindReplaceEngine {
    fun findAll(
        doc: Document,
        query: String,
        matchCase: Boolean = false,
        wholeWord: Boolean = false
    ): List<SearchMatch> {
        if (query.isEmpty()) return emptyList()
        val matches = mutableListOf<SearchMatch>()
        doc.body.forEachIndexed { blockIdx, block ->
            if (block is Block.ParagraphBlock) {
                val text = block.paragraph.plainText()
                var startIndex = 0
                while (startIndex <= text.length - query.length) {
                    val found = text.indexOf(query, startIndex, ignoreCase = !matchCase)
                    if (found < 0) break
                    val end = found + query.length
                    if (!wholeWord || isWholeWord(text, found, end)) {
                        matches.add(SearchMatch(blockIdx, found, end))
                    }
                    startIndex = found + query.length.coerceAtLeast(1)
                }
            }
        }
        return matches
    }

    fun replaceMatch(
        doc: Document,
        match: SearchMatch,
        replacement: String
    ): Document {
        val block = doc.body.getOrNull(match.blockIndex) as? Block.ParagraphBlock ?: return doc
        val oldText = block.paragraph.plainText()
        if (match.startOffset < 0 || match.endOffset > oldText.length || match.startOffset > match.endOffset) {
            return doc
        }
        val newText = oldText.substring(0, match.startOffset) + replacement + oldText.substring(match.endOffset)
        val updatedPara = block.paragraph.withReplacedText(newText)
        val body = doc.body.toMutableList()
        body[match.blockIndex] = block.copy(paragraph = updatedPara)
        return doc.copy(body = body)
    }

    fun replaceAll(
        doc: Document,
        query: String,
        replacement: String,
        matchCase: Boolean = false,
        wholeWord: Boolean = false
    ): Pair<Document, Int> {
        val matches = findAll(doc, query, matchCase, wholeWord)
        if (matches.isEmpty()) return doc to 0
        var current = doc
        // Replace in reverse order so offsets stay valid
        for (match in matches.asReversed()) {
            current = replaceMatch(current, match, replacement)
        }
        return current to matches.size
    }

    private fun isWholeWord(text: String, start: Int, end: Int): Boolean {
        val beforeOk = start == 0 || !text[start - 1].isLetterOrDigit()
        val afterOk = end >= text.length || !text[end].isLetterOrDigit()
        return beforeOk && afterOk
    }
}
