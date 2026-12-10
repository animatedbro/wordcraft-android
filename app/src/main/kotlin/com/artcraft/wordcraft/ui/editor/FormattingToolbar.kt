package com.artcraft.wordcraft.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.artcraft.wordcraft.ui.theme.WordCraftMotion
import com.artcraft.wordcraft.ui.theme.rememberReducedMotionEnabled
import com.artcraft.wordcraft.ui.theme.toComposeColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artcraft.wordcraft.R
import com.artcraft.wordcraft.editor.EditorCommand
import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.HighlightColor
import com.artcraft.wordcraft.model.Numbering
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.model.TextColorPalette
import com.artcraft.wordcraft.model.Underline

@Composable
fun FormattingToolbar(
    selection: DocSelection,
    charProps: CharProps,
    paraProps: ParaProps,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCommand: (EditorCommand) -> Unit,
    onOpenSheet: (EditorSheet) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val blockIdx = selection.start.blockIndex

    var showFontMenu by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showColorMenu by remember { mutableStateOf(false) }
    var showHighlightMenu by remember { mutableStateOf(false) }

    Surface(
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.cd_undo))
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.cd_redo))
            }
            ToolbarDivider()

            ToggleToolButton(
                icon = Icons.Default.FormatBold,
                contentDesc = stringResource(R.string.cd_bold),
                active = charProps.bold == true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCommand(EditorCommand.ToggleBold(selection))
                }
            )
            ToggleToolButton(
                icon = Icons.Default.FormatItalic,
                contentDesc = stringResource(R.string.cd_italic),
                active = charProps.italic == true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCommand(EditorCommand.ToggleItalic(selection))
                }
            )
            ToggleToolButton(
                icon = Icons.Default.FormatUnderlined,
                contentDesc = stringResource(R.string.cd_underline),
                active = charProps.underline != null && charProps.underline != Underline.NONE,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCommand(EditorCommand.ToggleUnderline(selection))
                }
            )
            ToggleToolButton(
                icon = Icons.Default.FormatStrikethrough,
                contentDesc = stringResource(R.string.cd_strikethrough),
                active = charProps.strike == true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCommand(EditorCommand.ToggleStrike(selection))
                }
            )

            ToolbarDivider()

            // Text color
            Box {
                IconButton(onClick = { showColorMenu = true }) {
                    Icon(
                        Icons.Default.FormatColorText,
                        contentDescription = stringResource(R.string.cd_text_color),
                        tint = charProps.colorRgb?.let { it.toComposeColor() }
                            ?: MaterialTheme.colorScheme.onSurface
                    )
                }
                DropdownMenu(expanded = showColorMenu, onDismissRequest = { showColorMenu = false }) {
                    for ((label, argb) in TextColorPalette.presets) {
                        DropdownMenuItem(
                            text = { Text(label) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .background(Color(argb), RoundedCornerShape(4.dp))
                                )
                            },
                            onClick = {
                                showColorMenu = false
                                val rgb = if (label == "Auto") null else (argb and 0xFFFFFFL).toInt()
                                onCommand(EditorCommand.SetTextColor(selection, rgb))
                            }
                        )
                    }
                }
            }

            // Highlight color
            Box {
                IconButton(onClick = { showHighlightMenu = true }) {
                    Icon(Icons.Default.Highlight, contentDescription = stringResource(R.string.cd_highlight_color))
                }
                DropdownMenu(expanded = showHighlightMenu, onDismissRequest = { showHighlightMenu = false }) {
                    val options = listOf(
                        HighlightColor.NONE to "None",
                        HighlightColor.YELLOW to "Yellow",
                        HighlightColor.GREEN to "Green",
                        HighlightColor.CYAN to "Cyan",
                        HighlightColor.MAGENTA to "Pink"
                    )
                    for ((hl, name) in options) {
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                showHighlightMenu = false
                                onCommand(EditorCommand.SetHighlight(selection, hl))
                            }
                        )
                    }
                }
            }

            // Font family
            Box {
                TextButton(onClick = { showFontMenu = true }) {
                    Text((charProps.font ?: "Calibri").take(8), maxLines = 1)
                }
                DropdownMenu(expanded = showFontMenu, onDismissRequest = { showFontMenu = false }) {
                    val fonts = listOf("Calibri", "Sans Serif", "Georgia", "Times New Roman", "JetBrains Mono", "Cursive")
                    for (f in fonts) {
                        DropdownMenuItem(
                            text = { Text(f) },
                            onClick = {
                                showFontMenu = false
                                onCommand(EditorCommand.SetFontFamily(selection, f))
                            }
                        )
                    }
                }
            }

            // Font size
            Box {
                TextButton(onClick = { showSizeMenu = true }) {
                    Text("${(charProps.sizePt ?: 11f).toInt()}pt")
                }
                DropdownMenu(expanded = showSizeMenu, onDismissRequest = { showSizeMenu = false }) {
                    val sizes = listOf(9f, 10f, 11f, 12f, 14f, 16f, 18f, 22f, 26f, 32f)
                    for (sz in sizes) {
                        DropdownMenuItem(
                            text = { Text("${sz.toInt()} pt") },
                            onClick = {
                                showSizeMenu = false
                                onCommand(EditorCommand.SetFontSize(selection, sz))
                            }
                        )
                    }
                }
            }

            ToolbarDivider()

            val curAlign = paraProps.align ?: Align.LEFT
            ToggleToolButton(
                icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                contentDesc = stringResource(R.string.cd_align_left),
                active = curAlign == Align.LEFT,
                onClick = { onCommand(EditorCommand.SetAlign(blockIdx, Align.LEFT)) }
            )
            ToggleToolButton(
                icon = Icons.Default.FormatAlignCenter,
                contentDesc = stringResource(R.string.cd_align_center),
                active = curAlign == Align.CENTER,
                onClick = { onCommand(EditorCommand.SetAlign(blockIdx, Align.CENTER)) }
            )
            ToggleToolButton(
                icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                contentDesc = stringResource(R.string.cd_align_right),
                active = curAlign == Align.RIGHT,
                onClick = { onCommand(EditorCommand.SetAlign(blockIdx, Align.RIGHT)) }
            )
            ToggleToolButton(
                icon = Icons.Default.FormatAlignJustify,
                contentDesc = stringResource(R.string.cd_align_justify),
                active = curAlign == Align.JUSTIFY,
                onClick = { onCommand(EditorCommand.SetAlign(blockIdx, Align.JUSTIFY)) }
            )

            ToolbarDivider()

            ToggleToolButton(
                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDesc = stringResource(R.string.cd_bullet_list),
                active = paraProps.numbering?.numId == Numbering.BULLET_NUM_ID,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCommand(EditorCommand.ToggleBulletList(blockIdx))
                }
            )
            ToggleToolButton(
                icon = Icons.Default.FormatListNumbered,
                contentDesc = stringResource(R.string.cd_numbered_list),
                active = paraProps.numbering != null && paraProps.numbering.numId != Numbering.BULLET_NUM_ID,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCommand(EditorCommand.ToggleNumberedList(blockIdx))
                }
            )
            IconButton(onClick = { onCommand(EditorCommand.IndentParagraph(blockIdx, -1)) }) {
                Icon(Icons.AutoMirrored.Filled.FormatIndentDecrease, contentDescription = stringResource(R.string.cd_outdent))
            }
            IconButton(onClick = { onCommand(EditorCommand.IndentParagraph(blockIdx, 1)) }) {
                Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, contentDescription = stringResource(R.string.cd_indent))
            }

            ToolbarDivider()

            IconButton(onClick = { onOpenSheet(EditorSheet.STYLES) }) {
                Icon(Icons.Default.TextFields, contentDescription = stringResource(R.string.cd_styles))
            }
            IconButton(onClick = { onOpenSheet(EditorSheet.INSERT) }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_insert))
            }
            IconButton(onClick = { onOpenSheet(EditorSheet.FORMATTING) }) {
                Icon(Icons.Default.Tune, contentDescription = stringResource(R.string.cd_more_formatting))
            }
        }
    }
}

@Composable
private fun ToggleToolButton(
    icon: ImageVector,
    contentDesc: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val containerColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = WordCraftMotion.standardTween(reducedMotion, WordCraftMotion.DURATION_SHORT_2),
        label = "toggle_container"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = WordCraftMotion.standardTween(reducedMotion, WordCraftMotion.DURATION_SHORT_2),
        label = "toggle_content"
    )
    val scale by animateFloatAsState(
        targetValue = if (active && !reducedMotion) 1.06f else 1.0f,
        animationSpec = WordCraftMotion.snappySpring(reducedMotion),
        label = "toggle_scale"
    )
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = modifier
            .semantics { selected = active }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Icon(icon, contentDescription = contentDesc)
    }
}

@Composable
private fun ToolbarDivider() {
    VerticalDivider(
        modifier = Modifier
            .height(24.dp)
            .padding(horizontal = 4.dp)
            .width(1.dp)
    )
}
