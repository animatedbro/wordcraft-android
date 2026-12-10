package com.artcraft.wordcraft.docx

import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.CoreProps
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.HeaderFooterContent
import com.artcraft.wordcraft.model.HighlightColor
import com.artcraft.wordcraft.model.NumRef
import com.artcraft.wordcraft.model.Numbering
import com.artcraft.wordcraft.model.PageOrientation
import com.artcraft.wordcraft.model.PageSizePreset
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.Paragraph
import com.artcraft.wordcraft.model.RowProps
import com.artcraft.wordcraft.model.SectionProps
import com.artcraft.wordcraft.model.Table
import com.artcraft.wordcraft.model.TableCell
import com.artcraft.wordcraft.model.TableRow
import com.artcraft.wordcraft.model.TextRun
import com.artcraft.wordcraft.model.Underline
import com.artcraft.wordcraft.model.newBlockId
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocxRoundTripTest {

    @Test
    fun roundTripPreservesContentFormattingTablesAndPassthrough() {
        val customXml = "<customData><item>42</item></customData>".toByteArray()
        val original = Document(
            body = listOf(
                Block.ParagraphBlock(
                    paragraph = Paragraph(
                        runs = listOf(TextRun("Project Brief")),
                        props = ParaProps(styleId = "Heading1", align = Align.CENTER)
                    )
                ),
                Block.ParagraphBlock(
                    paragraph = Paragraph(
                        runs = listOf(
                            TextRun("Bold", CharProps(bold = true, colorRgb = 0x2B47B5)),
                            TextRun(" and "),
                            TextRun("Link", CharProps(underline = Underline.SINGLE), hyperlinkUrl = "https://example.com"),
                            TextRun("!", CharProps(highlight = HighlightColor.YELLOW))
                        )
                    )
                ),
                Block.ParagraphBlock(
                    paragraph = Paragraph(
                        runs = listOf(TextRun("First bullet")),
                        props = ParaProps(numbering = NumRef(Numbering.BULLET_NUM_ID, 0), indentLeftPt = 36f)
                    )
                ),
                Block.TableBlock(
                    table = Table(
                        columnWidthsPt = listOf(200f, 200f),
                        rows = listOf(
                            TableRow(
                                id = newBlockId(),
                                cells = listOf(
                                    TableCell(newBlockId(), listOf(Paragraph.of("Col A"))),
                                    TableCell(newBlockId(), listOf(Paragraph.of("Col B")))
                                ),
                                props = RowProps(isHeader = true)
                            )
                        )
                    )
                )
            ),
            section = SectionProps(
                pageWidthPt = PageSizePreset.A4.widthPt,
                pageHeightPt = PageSizePreset.A4.heightPt,
                orientation = PageOrientation.PORTRAIT
            ),
            header = HeaderFooterContent(text = "Confidential", align = Align.RIGHT),
            footer = HeaderFooterContent(text = "WordCraft", align = Align.CENTER, showPageNumber = true),
            core = CoreProps(title = "Brief", creator = "Tester"),
            passthrough = mapOf("customXml/item1.xml" to customXml)
        )

        val bytes = ByteArrayOutputStream().use { out ->
            DocxWriter.write(original, out)
            out.toByteArray()
        }

        val parsed = DocxReader.read(ByteArrayInputStream(bytes))

        assertEquals("Brief", parsed.core.title)
        assertEquals("Tester", parsed.core.creator)
        assertEquals("Confidential", parsed.header.text)
        assertTrue(parsed.footer.showPageNumber)
        assertEquals(4, parsed.body.size)

        val p0 = (parsed.body[0] as Block.ParagraphBlock).paragraph
        assertEquals("Project Brief", p0.plainText())
        assertEquals("Heading1", p0.props.styleId)
        assertEquals(Align.CENTER, p0.props.align)

        val p1 = (parsed.body[1] as Block.ParagraphBlock).paragraph
        assertEquals("Bold and Link!", p1.plainText())
        assertEquals(true, p1.runs[0].props.bold)
        assertEquals("https://example.com", p1.runs[2].hyperlinkUrl)
        assertEquals(HighlightColor.YELLOW, p1.runs[3].props.highlight)

        val p2 = (parsed.body[2] as Block.ParagraphBlock).paragraph
        assertEquals(Numbering.BULLET_NUM_ID, p2.props.numbering?.numId)

        val tbl = (parsed.body[3] as Block.TableBlock).table
        assertEquals(1, tbl.rows.size)
        assertEquals("Col A", tbl.rows[0].cells[0].plainText())
        assertEquals("Col B", tbl.rows[0].cells[1].plainText())

        assertArrayEquals(customXml, parsed.passthrough["customXml/item1.xml"])
    }

    @Test(expected = DocxError.EncryptedDocument::class)
    fun encryptedPackageThrowsFriendlyError() {
        val bytes = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("EncryptedPackage"))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
            out.toByteArray()
        }
        DocxReader.read(ByteArrayInputStream(bytes))
    }
}
