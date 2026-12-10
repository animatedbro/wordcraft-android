package com.artcraft.wordcraft.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artcraft.wordcraft.R
import com.artcraft.wordcraft.editor.DocumentStats
import com.artcraft.wordcraft.editor.EditorCommand
import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.HeaderFooterContent
import com.artcraft.wordcraft.model.LineSpacing
import com.artcraft.wordcraft.model.PageMargins
import com.artcraft.wordcraft.model.PageOrientation
import com.artcraft.wordcraft.model.PageSizePreset
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.VertAlign
import com.artcraft.wordcraft.util.MeasurementUnit
import com.artcraft.wordcraft.util.UnitConverter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorBottomSheets(
    activeSheet: EditorSheet,
    document: Document,
    selection: DocSelection,
    charProps: CharProps,
    paraProps: ParaProps,
    activeTableCell: ActiveTableCell?,
    activeImageIndex: Int?,
    measurementUnit: MeasurementUnit,
    stats: DocumentStats,
    onCommand: (EditorCommand) -> Unit,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onDismiss: () -> Unit
) {
    if (activeSheet == EditorSheet.NONE) return
    val blockIdx = selection.start.blockIndex

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            when (activeSheet) {
                EditorSheet.FORMATTING -> {
                    Text(stringResource(R.string.sheet_formatting_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    Text("Character", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = charProps.vertAlign == VertAlign.SUPERSCRIPT,
                            onClick = {
                                val next = if (charProps.vertAlign == VertAlign.SUPERSCRIPT) VertAlign.BASELINE else VertAlign.SUPERSCRIPT
                                onCommand(EditorCommand.SetVertAlign(selection, next))
                            },
                            label = { Text("Superscript") }
                        )
                        FilterChip(
                            selected = charProps.vertAlign == VertAlign.SUBSCRIPT,
                            onClick = {
                                val next = if (charProps.vertAlign == VertAlign.SUBSCRIPT) VertAlign.BASELINE else VertAlign.SUBSCRIPT
                                onCommand(EditorCommand.SetVertAlign(selection, next))
                            },
                            label = { Text("Subscript") }
                        )
                        FilterChip(
                            selected = charProps.allCaps == true,
                            onClick = {
                                onCommand(EditorCommand.ApplyCharProps(selection) { it.copy(allCaps = !(it.allCaps ?: false)) })
                            },
                            label = { Text("All Caps") }
                        )
                        OutlinedButton(onClick = { onCommand(EditorCommand.ClearFormatting(selection)) }) {
                            Text("Clear Formatting")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Line Spacing", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    val curSpacing = paraProps.lineSpacing?.value ?: 1.15f
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (mult in listOf(1.0f, 1.15f, 1.5f, 2.0f)) {
                            FilterChip(
                                selected = kotlin.math.abs(curSpacing - mult) < 0.05f,
                                onClick = { onCommand(EditorCommand.SetLineSpacing(blockIdx, LineSpacing(mult))) },
                                label = { Text("${mult}x") }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    var spaceAfter by remember(paraProps) { mutableFloatStateOf(paraProps.spaceAfterPt ?: 8f) }
                    Text("Space After Paragraph: ${spaceAfter.toInt()} pt")
                    Slider(
                        value = spaceAfter,
                        onValueChange = { spaceAfter = it },
                        onValueChangeFinished = {
                            onCommand(EditorCommand.UpdateParaProps(blockIdx) { it.copy(spaceAfterPt = spaceAfter) })
                        },
                        valueRange = 0f..36f
                    )

                    Spacer(Modifier.height(8.dp))
                    ListItem(
                        headlineContent = { Text("Keep with next paragraph") },
                        trailingContent = {
                            Switch(
                                checked = paraProps.keepNext == true,
                                onCheckedChange = { checked ->
                                    onCommand(EditorCommand.UpdateParaProps(blockIdx) { it.copy(keepNext = checked) })
                                }
                            )
                        }
                    )
                }

                EditorSheet.STYLES -> {
                    Text(stringResource(R.string.sheet_styles_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    for (style in document.styles.paragraphStyles()) {
                        val selected = paraProps.styleId == style.id || (paraProps.styleId == null && style.id == "Normal")
                        ListItem(
                            headlineContent = { Text(style.name) },
                            supportingContent = { if (selected) Text("Active", color = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.clickable {
                                onCommand(EditorCommand.SetParagraphStyle(blockIdx, style.id))
                                onDismiss()
                            }
                        )
                    }
                }

                EditorSheet.PAGE_SETUP -> {
                    Text(stringResource(R.string.sheet_page_setup_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))

                    val currentPreset = PageSizePreset.matchSize(document.section.pageWidthPt, document.section.pageHeightPt)
                    Text("Paper Size", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (preset in PageSizePreset.entries) {
                            FilterChip(
                                selected = preset == currentPreset,
                                onClick = {
                                    onCommand(
                                        EditorCommand.UpdateSection(
                                            document.section.copy(
                                                pageWidthPt = preset.widthPt,
                                                pageHeightPt = preset.heightPt
                                            )
                                        )
                                    )
                                },
                                label = { Text(preset.name) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Orientation", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (orient in PageOrientation.entries) {
                            FilterChip(
                                selected = document.section.orientation == orient,
                                onClick = {
                                    onCommand(EditorCommand.UpdateSection(document.section.copy(orientation = orient)))
                                },
                                label = { Text(orient.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    var marginPt by remember(document.section) { mutableFloatStateOf(document.section.margins.leftPt) }
                    Text("Margins: ${UnitConverter.formatPt(marginPt, measurementUnit)}")
                    Slider(
                        value = marginPt,
                        onValueChange = { marginPt = it },
                        onValueChangeFinished = {
                            onCommand(
                                EditorCommand.UpdateSection(
                                    document.section.copy(
                                        margins = PageMargins(
                                            topPt = marginPt,
                                            bottomPt = marginPt,
                                            leftPt = marginPt,
                                            rightPt = marginPt
                                        )
                                    )
                                )
                            )
                        },
                        valueRange = 24f..144f
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text("Header & Footer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    var headerText by remember(document.header) { mutableStateOf(document.header.text) }
                    var footerText by remember(document.footer) { mutableStateOf(document.footer.text) }
                    var showPageNum by remember(document.footer) { mutableStateOf(document.footer.showPageNumber) }

                    OutlinedTextField(
                        value = headerText,
                        onValueChange = { headerText = it },
                        label = { Text("Header text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    )
                    OutlinedTextField(
                        value = footerText,
                        onValueChange = { footerText = it },
                        label = { Text("Footer text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    ) {
                        Text("Show page number in footer")
                        Switch(checked = showPageNum, onCheckedChange = { showPageNum = it })
                    }
                    Button(
                        onClick = {
                            onCommand(
                                EditorCommand.UpdateHeaderFooter(
                                    header = HeaderFooterContent(text = headerText, align = Align.CENTER),
                                    footer = HeaderFooterContent(text = footerText, align = Align.CENTER, showPageNumber = showPageNum)
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        Text("Apply Header & Footer")
                    }
                }

                EditorSheet.INSERT -> {
                    Text(stringResource(R.string.sheet_insert_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))

                    var tableRows by remember { mutableIntStateOf(3) }
                    var tableCols by remember { mutableIntStateOf(3) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Table ($tableRows × $tableCols)")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { tableRows = (tableRows % 8) + 1 }) { Text("Rows: $tableRows") }
                            OutlinedButton(onClick = { tableCols = (tableCols % 6) + 1 }) { Text("Cols: $tableCols") }
                            Button(onClick = {
                                onCommand(EditorCommand.InsertTable(blockIdx, tableRows, tableCols))
                                onDismiss()
                            }) { Text("Insert") }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ListItem(
                        headlineContent = { Text("Image from Photo Library") },
                        modifier = Modifier.clickable { onDismiss(); onPickPhoto() }
                    )
                    ListItem(
                        headlineContent = { Text("Take Photo with Camera") },
                        modifier = Modifier.clickable { onDismiss(); onTakePhoto() }
                    )
                    ListItem(
                        headlineContent = { Text("Hyperlink") },
                        modifier = Modifier.clickable {
                            onCommand(EditorCommand.InsertHyperlink(selection, "https://example.com", "Link"))
                            onDismiss()
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Page Break") },
                        modifier = Modifier.clickable {
                            onCommand(EditorCommand.InsertPageBreak(blockIdx))
                            onDismiss()
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Horizontal Rule") },
                        modifier = Modifier.clickable {
                            onCommand(EditorCommand.InsertHorizontalRule(blockIdx))
                            onDismiss()
                        }
                    )

                    Text("Special Characters", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    val symbols = listOf("—", "–", "•", "©", "®", "™", "°", "±", "×", "÷", "€", "£", "₹", "→")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (sym in symbols) {
                            OutlinedButton(onClick = {
                                val p = (document.body.getOrNull(blockIdx) as? Block.ParagraphBlock)?.paragraph
                                if (p != null) {
                                    val txt = p.plainText()
                                    val off = selection.start.offset.coerceIn(0, txt.length)
                                    val updated = txt.substring(0, off) + sym + txt.substring(off)
                                    onCommand(EditorCommand.UpdateParagraphText(blockIdx, updated, off + sym.length))
                                }
                                onDismiss()
                            }) {
                                Text(sym)
                            }
                        }
                    }
                }

                EditorSheet.TABLE -> {
                    val cell = activeTableCell
                    Text(stringResource(R.string.sheet_table_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    if (cell == null) {
                        Text("Tap a table cell first to edit its structure.")
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                onCommand(EditorCommand.AddTableRow(cell.blockIndex, cell.rowIndex))
                            }) { Text("Add Row Below") }
                            OutlinedButton(onClick = {
                                onCommand(EditorCommand.DeleteTableRow(cell.blockIndex, cell.rowIndex))
                                onDismiss()
                            }) { Text("Delete Row") }
                            OutlinedButton(onClick = {
                                onCommand(EditorCommand.AddTableColumn(cell.blockIndex, cell.colIndex))
                            }) { Text("Add Column Right") }
                            OutlinedButton(onClick = {
                                onCommand(EditorCommand.DeleteTableColumn(cell.blockIndex, cell.colIndex))
                                onDismiss()
                            }) { Text("Delete Column") }
                            OutlinedButton(onClick = {
                                onCommand(EditorCommand.MergeCellRight(cell.blockIndex, cell.rowIndex, cell.colIndex))
                            }) { Text("Merge Right") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Cell Shading", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val shades = listOf(null to "None", 0xF1F5F9 to "Slate", 0xDBEAFE to "Blue", 0xDCFCE7 to "Green", 0xFEF9C3 to "Yellow")
                            for ((rgb, name) in shades) {
                                FilterChip(
                                    selected = false,
                                    onClick = { onCommand(EditorCommand.SetTableCellShading(cell.blockIndex, cell.rowIndex, cell.colIndex, rgb)) },
                                    label = { Text(name) }
                                )
                            }
                        }
                        val tableBlock = document.body.getOrNull(cell.blockIndex) as? Block.TableBlock
                        val curW = tableBlock?.table?.columnWidthsPt?.getOrNull(cell.colIndex) ?: 120f
                        var widthVal by remember(cell) { mutableFloatStateOf(curW) }
                        Text("Column Width: ${UnitConverter.formatPt(widthVal, measurementUnit)}")
                        Slider(
                            value = widthVal,
                            onValueChange = { widthVal = it },
                            onValueChangeFinished = {
                                onCommand(EditorCommand.SetTableColumnWidth(cell.blockIndex, cell.colIndex, widthVal))
                            },
                            valueRange = 48f..360f
                        )
                    }
                }

                EditorSheet.STATS -> {
                    Text(stringResource(R.string.sheet_stats_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    StatRow("Words", stats.wordCount.toString())
                    StatRow("Characters (with spaces)", stats.charCountWithSpaces.toString())
                    StatRow("Characters (no spaces)", stats.charCountWithoutSpaces.toString())
                    StatRow("Paragraphs", stats.paragraphCount.toString())
                    StatRow("Estimated Pages", stats.estimatedPages.toString())
                    StatRow("Reading Time", "${stats.readingTimeMinutes} min")
                }

                EditorSheet.HYPERLINK -> {
                    Text("Insert Hyperlink", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    var url by remember { mutableStateOf("https://") }
                    var label by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Display text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            onCommand(EditorCommand.InsertHyperlink(selection, url.trim(), label.trim()))
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }

                EditorSheet.IMAGE_EDIT -> {
                    val idx = activeImageIndex
                    val imgBlock = idx?.let { document.body.getOrNull(it) as? Block.ImageBlock }
                    Text("Image Properties", style = MaterialTheme.typography.titleLarge)
                    if (idx != null && imgBlock != null) {
                        val ratio = imgBlock.heightPt / imgBlock.widthPt.coerceAtLeast(1f)
                        var w by remember(imgBlock) { mutableFloatStateOf(imgBlock.widthPt) }
                        var alt by remember(imgBlock) { mutableStateOf(imgBlock.altText) }
                        var align by remember(imgBlock) { mutableStateOf(imgBlock.align) }

                        Spacer(Modifier.height(8.dp))
                        Text("Width: ${UnitConverter.formatPt(w, measurementUnit)}")
                        Slider(value = w, onValueChange = { w = it }, valueRange = 60f..480f)
                        OutlinedTextField(
                            value = alt,
                            onValueChange = { alt = it },
                            label = { Text("Alt text (accessibility)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (a in listOf(Align.LEFT, Align.CENTER, Align.RIGHT)) {
                                FilterChip(
                                    selected = align == a,
                                    onClick = { align = a },
                                    label = { Text(a.name) }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onCommand(EditorCommand.DeleteBlock(idx))
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.action_delete))
                            }
                            Button(
                                onClick = {
                                    onCommand(EditorCommand.UpdateImage(idx, w, w * ratio, alt, align))
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.action_apply))
                            }
                        }
                    }
                }

                EditorSheet.NONE -> Unit
            }

            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text("Close")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}
