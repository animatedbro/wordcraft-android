package com.artcraft.wordcraft.render

import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.Paragraph
import com.artcraft.wordcraft.model.SectionProps
import org.junit.Assert.assertEquals
import org.junit.Test

class PagePaginatorTest {
    @Test
    fun explicitPageBreakSplitsIntoMultiplePages() {
        val doc = Document(
            body = listOf(
                Block.ParagraphBlock(paragraph = Paragraph.of("Page one content")),
                Block.PageBreakBlock(),
                Block.ParagraphBlock(paragraph = Paragraph.of("Page two content"))
            ),
            section = SectionProps()
        )
        val pages = PagePaginator.paginate(doc)
        assertEquals(2, pages.size)
        assertEquals(1, pages[0].pageNumber)
        assertEquals(2, pages[1].pageNumber)
        assertEquals(listOf(0), pages[0].blockIndices)
        assertEquals(listOf(2), pages[1].blockIndices)
    }

    @Test
    fun emptyDocumentStillProducesSinglePage() {
        val doc = Document(body = emptyList())
        val pages = PagePaginator.paginate(doc)
        assertEquals(1, pages.size)
    }
}
