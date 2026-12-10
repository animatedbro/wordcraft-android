package com.artcraft.wordcraft.model

enum class TemplateKind(
    val title: String,
    val subtitle: String
) {
    BLANK("Blank Document", "Start with a clean page"),
    LETTER("Formal Letter", "Sender, recipient, salutation, and closing"),
    RESUME("Resume", "Experience, education, and skills layout"),
    REPORT("Structured Report", "Title, executive summary, sections, and table"),
    MEETING_NOTES("Meeting Notes", "Date, attendees, agenda, and action items"),
    ESSAY("Academic Essay", "Title, author line, and double-spaced body");

    fun createDocument(
        defaultFont: String = "Calibri",
        defaultSizePt: Float = 11f,
        pageSize: PageSizePreset = PageSizePreset.LETTER
    ): Document {
        val baseChar = CharProps(font = defaultFont, sizePt = defaultSizePt)
        val section = SectionProps(pageWidthPt = pageSize.widthPt, pageHeightPt = pageSize.heightPt)
        val blocks: List<Block> = when (this) {
            BLANK -> listOf(Block.ParagraphBlock(paragraph = Paragraph.of("", baseChar)))
            LETTER -> listOf(
                p("Your Name", baseChar.copy(bold = true, sizePt = 13f)),
                p("123 Street Address, City, Postal Code", baseChar),
                p("email@example.com", baseChar),
                p("", baseChar),
                p("Date", baseChar),
                p("", baseChar),
                p("Recipient Name\nOrganization\nAddress", baseChar),
                p("", baseChar),
                p("Dear Recipient,", baseChar),
                p("Write the opening paragraph of your letter here, stating your purpose clearly and concisely.", baseChar),
                p("Add supporting details or context in the body paragraphs.", baseChar),
                p("", baseChar),
                p("Sincerely,", baseChar),
                p("Your Name", baseChar.copy(bold = true))
            )
            RESUME -> listOf(
                styled("Your Name", "Title"),
                p("City, Country  •  email@example.com  •  +1 555 0100", baseChar.copy(colorRgb = 0x475569)),
                Block.HorizontalRuleBlock(),
                styled("Summary", "Heading1"),
                p("Concise overview of your background, strengths, and career focus.", baseChar),
                styled("Experience", "Heading1"),
                p("Role Title — Company Name", baseChar.copy(bold = true)),
                p("2023 – Present", baseChar.copy(italic = true, colorRgb = 0x64748B)),
                bullet("Led key initiatives and delivered measurable outcomes.", baseChar),
                bullet("Collaborated across engineering and design teams.", baseChar),
                styled("Education", "Heading1"),
                p("Degree in Field — University Name", baseChar.copy(bold = true))
            )
            REPORT -> listOf(
                styled("Quarterly Project Report", "Title"),
                styled("Prepared by Team Name", "Subtitle"),
                styled("1. Executive Summary", "Heading1"),
                p("Summarize the key findings, milestones, and recommendations in this section.", baseChar),
                styled("2. Key Metrics", "Heading1"),
                Block.TableBlock(
                    table = Table(
                        columnWidthsPt = listOf(160f, 150f, 150f),
                        rows = listOf(
                            TableRow(
                                id = newBlockId(),
                                cells = listOf(
                                    TableCell(newBlockId(), listOf(Paragraph.of("Metric", baseChar.copy(bold = true)))),
                                    TableCell(newBlockId(), listOf(Paragraph.of("Target", baseChar.copy(bold = true)))),
                                    TableCell(newBlockId(), listOf(Paragraph.of("Actual", baseChar.copy(bold = true))))
                                ),
                                props = RowProps(isHeader = true)
                            ),
                            TableRow(
                                id = newBlockId(),
                                cells = listOf(
                                    TableCell(newBlockId(), listOf(Paragraph.of("Milestone Completion", baseChar))),
                                    TableCell(newBlockId(), listOf(Paragraph.of("100%", baseChar))),
                                    TableCell(newBlockId(), listOf(Paragraph.of("95%", baseChar)))
                                )
                            )
                        )
                    )
                ),
                styled("3. Next Steps", "Heading1"),
                bullet("Finalize review and share action items.", baseChar)
            )
            MEETING_NOTES -> listOf(
                styled("Meeting Notes", "Title"),
                p("Date: Today   |   Attendees: List participants", baseChar.copy(colorRgb = 0x475569)),
                styled("Agenda", "Heading1"),
                numbered("Topic one", baseChar),
                numbered("Topic two", baseChar),
                styled("Discussion Notes", "Heading1"),
                p("Capture key decisions and open questions here.", baseChar),
                styled("Action Items", "Heading1"),
                bullet("[Owner] Follow-up task and due date", baseChar)
            )
            ESSAY -> listOf(
                styled("Essay Title", "Title"),
                p("Author Name  •  Course / Publication", baseChar.copy(colorRgb = 0x475569)),
                p(
                    "Begin your introduction with a clear thesis statement and context for the reader.",
                    baseChar,
                    ParaProps(lineSpacing = LineSpacing(2.0f), indentFirstPt = 36f)
                ),
                p(
                    "Develop your main argument across focused paragraphs with supporting evidence.",
                    baseChar,
                    ParaProps(lineSpacing = LineSpacing(2.0f), indentFirstPt = 36f)
                )
            )
        }
        return Document(
            body = blocks,
            section = section,
            core = CoreProps(title = if (this == BLANK) "Untitled Document" else title)
        )
    }

    private fun p(text: String, charProps: CharProps, paraProps: ParaProps = ParaProps.EMPTY): Block.ParagraphBlock =
        Block.ParagraphBlock(paragraph = Paragraph.of(text, charProps, paraProps))

    private fun styled(text: String, styleId: String): Block.ParagraphBlock =
        Block.ParagraphBlock(paragraph = Paragraph.of(text, CharProps.EMPTY, ParaProps(styleId = styleId)))

    private fun bullet(text: String, charProps: CharProps): Block.ParagraphBlock =
        Block.ParagraphBlock(
            paragraph = Paragraph.of(
                text,
                charProps,
                ParaProps(numbering = NumRef(Numbering.BULLET_NUM_ID, 0), indentLeftPt = 36f)
            )
        )

    private fun numbered(text: String, charProps: CharProps): Block.ParagraphBlock =
        Block.ParagraphBlock(
            paragraph = Paragraph.of(
                text,
                charProps,
                ParaProps(numbering = NumRef(Numbering.DECIMAL_NUM_ID, 0), indentLeftPt = 36f)
            )
        )
}
