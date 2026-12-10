package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

import java.util.UUID

fun newBlockId(): String = UUID.randomUUID().toString()

@Immutable
sealed interface Block {
    val id: String

    data class ParagraphBlock(
        override val id: String = newBlockId(),
        val paragraph: Paragraph = Paragraph()
    ) : Block

    data class TableBlock(
        override val id: String = newBlockId(),
        val table: Table
    ) : Block

    data class ImageBlock(
        override val id: String = newBlockId(),
        val mediaKey: String,
        val widthPt: Float = 240f,
        val heightPt: Float = 180f,
        val altText: String = "",
        val align: Align = Align.CENTER
    ) : Block

    data class PageBreakBlock(
        override val id: String = newBlockId()
    ) : Block

    data class HorizontalRuleBlock(
        override val id: String = newBlockId()
    ) : Block
}
