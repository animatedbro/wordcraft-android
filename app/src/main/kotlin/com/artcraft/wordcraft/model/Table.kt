package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

enum class VMerge {
    NONE,
    RESTART,
    CONTINUE
}

enum class CellVAlign(val ooxml: String) {
    TOP("top"),
    CENTER("center"),
    BOTTOM("bottom");

    companion object {
        fun fromOoxml(value: String?): CellVAlign =
            entries.firstOrNull { it.ooxml.equals(value, ignoreCase = true) } ?: TOP
    }
}

@Immutable
data class CellProps(
    val colSpan: Int = 1,
    val vMerge: VMerge = VMerge.NONE,
    val shadingRgb: Int? = null,
    val vAlign: CellVAlign = CellVAlign.TOP,
    val widthPt: Float? = null,
    val borders: Borders? = null
)

@Immutable
data class TableCell(
    val id: String,
    val paragraphs: List<Paragraph> = listOf(Paragraph()),
    val props: CellProps = CellProps()
) {
    fun plainText(): String = paragraphs.joinToString("\n") { it.plainText() }
}

@Immutable
data class RowProps(
    val isHeader: Boolean = false,
    val cantSplit: Boolean = false,
    val minHeightPt: Float? = null
)

@Immutable
data class TableRow(
    val id: String,
    val cells: List<TableCell>,
    val props: RowProps = RowProps()
)

@Immutable
data class TableProps(
    val styleId: String? = null,
    val borders: Borders = Borders(
        top = BorderSpec(),
        bottom = BorderSpec(),
        left = BorderSpec(),
        right = BorderSpec()
    ),
    val insideHBorders: BorderSpec? = BorderSpec(),
    val insideVBorders: BorderSpec? = BorderSpec(),
    val align: Align = Align.LEFT,
    val cellPaddingPt: Float = 5f
)

@Immutable
data class Table(
    val columnWidthsPt: List<Float>,
    val rows: List<TableRow>,
    val props: TableProps = TableProps()
) {
    val columnCount: Int
        get() = columnWidthsPt.size

    companion object {
        fun create(rows: Int, cols: Int, totalWidthPt: Float = 468f, idFactory: () -> String): Table {
            val safeCols = cols.coerceIn(1, 12)
            val safeRows = rows.coerceIn(1, 100)
            val colWidth = totalWidthPt / safeCols
            val widths = List(safeCols) { colWidth }
            val tableRows = List(safeRows) { r ->
                TableRow(
                    id = idFactory(),
                    cells = List(safeCols) {
                        TableCell(id = idFactory())
                    },
                    props = RowProps(isHeader = r == 0)
                )
            }
            return Table(columnWidthsPt = widths, rows = tableRows)
        }
    }
}
