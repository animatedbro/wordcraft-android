package com.artcraft.wordcraft.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.artcraft.wordcraft.ui.theme.WordCraftThemeTokens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.artcraft.wordcraft.editor.EditorCommand
import com.artcraft.wordcraft.editor.SearchMatch
import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.render.PagePaginator

@Composable
fun PrintLayoutView(
    document: Document,
    listState: LazyListState,
    isEditMode: Boolean,
    selection: DocSelection,
    activeTableCell: ActiveTableCell?,
    zoom: Float,
    paperColor: Color,
    paperTextColor: Color,
    searchMatches: List<SearchMatch>,
    onCommand: (EditorCommand) -> Unit,
    onSelectionChange: (DocSelection) -> Unit,
    onTapInReadMode: () -> Unit,
    onHyperlinkTap: (String) -> Unit,
    onSelectTableCell: (Int, Int, Int) -> Unit,
    onOpenTableSheet: () -> Unit,
    onSelectImageBlock: (Int) -> Unit,
    onShortcutSave: () -> Unit,
    onShortcutFind: () -> Unit,
    onShortcutPrint: () -> Unit,
    onShortcutZoom: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit
) {
    val pages = remember(document) { PagePaginator.paginate(document) }
    val pageWidthDp = (document.section.effectiveWidthPt * zoom * 0.65f).coerceAtLeast(260f).dp
    val padH = (document.section.margins.leftPt * zoom * 0.45f).coerceIn(12f, 64f).dp
    val padV = (document.section.margins.topPt * zoom * 0.45f).coerceIn(14f, 64f).dp

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(pages, key = { it.pageNumber }) { page ->
            Surface(
                color = paperColor,
                shadowElevation = 4.dp,
                modifier = Modifier.widthIn(max = pageWidthDp).fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = padH, vertical = padV)) {
                    if (!document.header.isEmpty()) {
                        val headerText = buildString {
                            append(document.header.text)
                            if (document.header.showPageNumber) {
                                if (isNotEmpty()) append("  •  ")
                                append(page.pageNumber)
                            }
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = WordCraftThemeTokens.colors.mutedInk,
                            textAlign = when (document.header.align) {
                                Align.CENTER -> TextAlign.Center
                                Align.RIGHT -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        )
                    }

                    val counters = IntArray(9)
                    for (idx in page.blockIndices) {
                        val block = document.body.getOrNull(idx) ?: continue
                        when (block) {
                            is Block.ParagraphBlock -> {
                                val num = block.paragraph.props.numbering
                                val label = if (num != null) {
                                    val lvl = num.level.coerceIn(0, 8)
                                    counters[lvl]++
                                    for (i in (lvl + 1)..8) counters[i] = 0
                                    document.numbering.formatLabel(num.numId, lvl, counters)
                                } else null
                                ParagraphBlockEditor(
                                    blockIndex = idx,
                                    paragraph = block.paragraph,
                                    listLabel = label,
                                    styleSheet = document.styles,
                                    isEditMode = isEditMode,
                                    isFocusedBlock = selection.start.blockIndex == idx,
                                    selection = selection,
                                    zoom = zoom,
                                    paperTextColor = paperTextColor,
                                    searchMatches = searchMatches,
                                    onCommand = onCommand,
                                    onSelectionChange = onSelectionChange,
                                    onTapInReadMode = onTapInReadMode,
                                    onHyperlinkTap = onHyperlinkTap,
                                    onShortcutSave = onShortcutSave,
                                    onShortcutFind = onShortcutFind,
                                    onShortcutPrint = onShortcutPrint,
                                    onShortcutZoom = onShortcutZoom,
                                    onUndo = onUndo,
                                    onRedo = onRedo
                                )
                            }
                            is Block.TableBlock -> {
                                TableBlockEditor(
                                    blockIndex = idx,
                                    table = block.table,
                                    isEditMode = isEditMode,
                                    activeCell = activeTableCell,
                                    zoom = zoom,
                                    paperTextColor = paperTextColor,
                                    onCommand = onCommand,
                                    onSelectCell = { r, c -> onSelectTableCell(idx, r, c) },
                                    onOpenTableSheet = onOpenTableSheet
                                )
                            }
                            is Block.ImageBlock -> {
                                ImageBlockView(
                                    block = block,
                                    mediaBytes = document.media[block.mediaKey],
                                    isEditMode = isEditMode,
                                    zoom = zoom,
                                    onClick = { onSelectImageBlock(idx) }
                                )
                            }
                            is Block.HorizontalRuleBlock -> {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            }
                            is Block.PageBreakBlock -> Unit
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    if (!document.footer.isEmpty()) {
                        val footerText = buildString {
                            append(document.footer.text)
                            if (document.footer.showPageNumber) {
                                if (isNotEmpty()) append("  •  ")
                                append("Page ${page.pageNumber} of ${pages.size}")
                            }
                        }
                        Text(
                            text = footerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = WordCraftThemeTokens.colors.mutedInk,
                            textAlign = when (document.footer.align) {
                                Align.CENTER -> TextAlign.Center
                                Align.RIGHT -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                text = "Page ${page.pageNumber} of ${pages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WordCraftThemeTokens.colors.tableGridBorder
                            )
                        }
                    }
                }
            }
        }
    }
}
