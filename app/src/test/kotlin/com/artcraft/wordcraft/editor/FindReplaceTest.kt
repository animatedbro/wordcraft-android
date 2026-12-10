package com.artcraft.wordcraft.editor

import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document
import org.junit.Assert.assertEquals
import org.junit.Test

class FindReplaceTest {

    @Test
    fun findAndReplaceRespectsWholeWordAndCase() {
        val doc = Document.fromPlainText("Cat scatter cat CAT")
        val allInsensitive = FindReplaceEngine.findAll(doc, "cat", matchCase = false, wholeWord = false)
        assertEquals(4, allInsensitive.size)

        val wholeWordSensitive = FindReplaceEngine.findAll(doc, "cat", matchCase = true, wholeWord = true)
        assertEquals(1, wholeWordSensitive.size)

        val (replacedDoc, count) = FindReplaceEngine.replaceAll(doc, "cat", "dog", matchCase = true, wholeWord = true)
        assertEquals(1, count)
        val resultText = (replacedDoc.body[0] as Block.ParagraphBlock).paragraph.plainText()
        assertEquals("Cat scatter dog CAT", resultText)
    }
}
