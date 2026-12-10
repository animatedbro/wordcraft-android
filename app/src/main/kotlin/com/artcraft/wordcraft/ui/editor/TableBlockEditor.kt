package com.artcraft.wordcraft.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.artcraft.wordcraft.ui.theme.WordCraftThemeTokens
import com.artcraft.wordcraft.ui.theme.toComposeColor
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artcraft.wordcraft.editor.EditorCommand
import com.artcraft.wordcraft.model.Table

@Composable
fun TableBlockEditor(
    blockIndex: Int,
    table: Table,
    isEditMode: Boolean,
    activeCell: ActiveTableCell?,
    zoom: Float,
    paperTextColor: Color,
    onCommand: (EditorCommand) -> Unit,
    onSelectCell: (rowIndex: Int, colIndex: Int) -> Unit,
    onOpenTableSheet: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        if (isEditMode && activeCell?.blockIndex == blockIndex) {
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onOpenTableSheet) {
                    Text("Edit Table (Row ${activeCell.rowIndex + 1}, Col ${activeCell.colIndex + 1})")
                }
            }
        }
        Column(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .border(1.dp, WordCraftThemeTokens.colors.tableGridBorder)
        ) {
            table.rows.forEachIndexed { rIdx, row ->
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    var colCursor = 0
                    row.cells.forEachIndexed { cIdx, cell ->
                        val span = cell.props.colSpan.coerceAtLeast(1)
                        val widthDp = ((0 until span).sumOf { off ->
                            table.columnWidthsPt.getOrElse(colCursor + off) { 120f }.toDouble()
                        }.toFloat() * zoom * 0.72f).coerceAtLeast(64f).dp
                        colCursor += span

                        val isSelected = activeCell?.blockIndex == blockIndex &&
                            activeCell.rowIndex == rIdx && activeCell.colIndex == cIdx
                        val cellBg = cell.props.shadingRgb?.let { it.toComposeColor() }
                            ?: if (row.props.isHeader) WordCraftThemeTokens.colors.tableHeaderBackground else Color.Transparent

                        Box(
                            modifier = Modifier
                                .width(widthDp)
                                .fillMaxHeight()
                                .background(cellBg)
                                .border(
                                    width = if (isSelected) 2.dp else 0.5.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else WordCraftThemeTokens.colors.tableGridBorder
                                )
                                .clickable { onSelectCell(rIdx, cIdx) }
                                .padding(8.dp)
                        ) {
                            val text = cell.plainText()
                            if (isEditMode) {
                                BasicTextField(
                                    value = text,
                                    onValueChange = { updated ->
                                        onSelectCell(rIdx, cIdx)
                                        onCommand(EditorCommand.UpdateTableCellText(blockIndex, rIdx, cIdx, updated))
                                    },
                                    textStyle = TextStyle(
                                        fontSize = (11f * zoom).sp,
                                        fontWeight = if (row.props.isHeader) FontWeight.SemiBold else FontWeight.Normal,
                                        color = paperTextColor
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    text = text,
                                    fontSize = (11f * zoom).sp,
                                    fontWeight = if (row.props.isHeader) FontWeight.SemiBold else FontWeight.Normal,
                                    color = paperTextColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
