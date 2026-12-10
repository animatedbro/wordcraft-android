package com.artcraft.wordcraft.editor

import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.Paragraph
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentStatsTest {
    @Test
    fun computesWordCountsAndExtractsOutlineHeadings() {
        val doc = Document(
            body = listOf(
                Block.ParagraphBlock(paragraph = Paragraph.of("Quarterly Report").copy(props = ParaProps(styleId = "Title"))),
                Block.ParagraphBlock(paragraph = Paragraph.of("Overview").copy(props = ParaProps(styleId = "Heading1"))),
                Block.ParagraphBlock(paragraph = Paragraph.of("Revenue grew twenty percent year over year."))
            )
        )
        val stats = DocumentStatsCalculator.compute(doc)
        assertEquals(10, stats.wordCount)
        assertEquals(3, stats.paragraphCount)

        val outline = DocumentStatsCalculator.extractOutline(doc)
        assertEquals(2, outline.size)
        assertEquals(0, outline[0].level)
        assertEquals("Quarterly Report", outline[0].title)
        assertEquals(1, outline[1].level)
        assertEquals("Overview", outline[1].title)
    }
}
