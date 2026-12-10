package com.artcraft.wordcraft.ui.editor

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import com.artcraft.wordcraft.ui.theme.WordCraftThemeTokens
import com.artcraft.wordcraft.ui.theme.toComposeColor
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artcraft.wordcraft.docx.StyleResolver
import com.artcraft.wordcraft.editor.EditorCommand
import com.artcraft.wordcraft.editor.SearchMatch
import com.artcraft.wordcraft.model.Align
import com.artcraft.wordcraft.model.DocPosition
import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.HighlightColor
import com.artcraft.wordcraft.model.Paragraph
import com.artcraft.wordcraft.model.StyleSheet
import com.artcraft.wordcraft.model.Underline
import com.artcraft.wordcraft.model.VertAlign

@Composable
fun ParagraphBlockEditor(
    blockIndex: Int,
    paragraph: Paragraph,
    listLabel: String?,
    styleSheet: StyleSheet,
    isEditMode: Boolean,
    isFocusedBlock: Boolean,
    selection: DocSelection,
    zoom: Float,
    paperTextColor: Color,
    searchMatches: List<SearchMatch>,
    onCommand: (EditorCommand) -> Unit,
    onSelectionChange: (DocSelection) -> Unit,
    onTapInReadMode: () -> Unit,
    onHyperlinkTap: (String) -> Unit,
    onShortcutSave: () -> Unit,
    onShortcutFind: () -> Unit,
    onShortcutPrint: () -> Unit,
    onShortcutZoom: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit
) {
    val pProps = StyleResolver.resolveParagraphProps(paragraph.props, styleSheet)
    val plainText = paragraph.plainText()

    val searchHighlightColor = WordCraftThemeTokens.colors.searchMatchBackground
    val annotated = remember(paragraph, styleSheet, paperTextColor, searchMatches, blockIndex, searchHighlightColor) {
        buildParagraphAnnotatedString(paragraph, styleSheet, paperTextColor, searchMatches, blockIndex, searchHighlightColor)
    }

    val textAlign = when (pProps.align) {
        Align.CENTER -> TextAlign.Center
        Align.RIGHT -> TextAlign.End
        Align.JUSTIFY -> TextAlign.Justify
        else -> TextAlign.Start
    }

    val baseFontSize = (StyleResolver.resolveCharProps(
        paragraph.charPropsAt(0),
        paragraph.props.styleId,
        styleSheet
    ).sizePt ?: 11f) * zoom

    val lineHeight = (baseFontSize * (pProps.lineSpacing?.value ?: 1.15f) * 1.32f).sp
    val indentStartDp = ((pProps.indentLeftPt ?: 0f) * zoom * 0.7f).dp
    val indentEndDp = ((pProps.indentRightPt ?: 0f) * zoom * 0.7f).dp
    val spaceBeforeDp = ((pProps.spaceBeforePt ?: 0f) * zoom * 0.6f).dp
    val spaceAfterDp = ((pProps.spaceAfterPt ?: 6f) * zoom * 0.6f).dp
    val bgColor = pProps.shadingRgb?.toComposeColor() ?: Color.Transparent

    val isHeading = paragraph.props.styleId?.startsWith("Heading") == true || paragraph.props.styleId == "Title"
    val focusRequester = remember { FocusRequester() }

    val rowModifier = Modifier
        .fillMaxWidth()
        .background(bgColor)
        .padding(
            start = indentStartDp,
            end = indentEndDp,
            top = spaceBeforeDp,
            bottom = spaceAfterDp
        )
        .then(if (isHeading) Modifier.semantics { heading() } else Modifier)

    Row(modifier = rowModifier) {
        if (!listLabel.isNullOrEmpty()) {
            Text(
                text = listLabel,
                fontSize = baseFontSize.sp,
                color = paperTextColor,
                modifier = Modifier
                    .widthIn(min = (24 * zoom).dp)
                    .padding(end = 6.dp)
            )
        }

        if (!isEditMode) {
            var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
            Text(
                text = annotated,
                style = TextStyle(
                    fontSize = baseFontSize.sp,
                    lineHeight = lineHeight,
                    textAlign = textAlign,
                    color = paperTextColor
                ),
                onTextLayout = { layoutResult = it },
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(annotated) {
                        detectTapGestures { pos ->
                            val offset = layoutResult?.getOffsetForPosition(pos)
                            val link = offset?.let { off ->
                                annotated.getStringAnnotations("URL", off, off).firstOrNull()?.item
                            }
                            if (link != null) {
                                onHyperlinkTap(link)
                            } else {
                                onTapInReadMode()
                            }
                        }
                    }
            )
        } else {
            val targetSelection = if (isFocusedBlock) {
                val s = selection.start.offset.coerceIn(0, plainText.length)
                val e = selection.end.offset.coerceIn(0, plainText.length)
                TextRange(s, e)
            } else {
                TextRange(plainText.length)
            }

            var tfv by remember(blockIndex) {
                mutableStateOf(TextFieldValue(annotatedString = annotated, selection = targetSelection))
            }

            LaunchedEffect(annotated, isFocusedBlock, targetSelection) {
                if (tfv.text != annotated.text || (isFocusedBlock && tfv.selection != targetSelection)) {
                    tfv = tfv.copy(annotatedString = annotated, selection = targetSelection)
                } else {
                    tfv = tfv.copy(annotatedString = annotated)
                }
            }

            LaunchedEffect(isFocusedBlock) {
                if (isFocusedBlock) {
                    runCatching { focusRequester.requestFocus() }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = tfv,
                    onValueChange = { next ->
                        val oldText = tfv.text
                        val newText = next.text
                        if (newText != oldText) {
                            // Detect newline entered via software keyboard
                            if (newText.length == oldText.length + 1 &&
                                next.selection.start > 0 &&
                                newText[next.selection.start - 1] == '\n'
                            ) {
                                val splitAt = next.selection.start - 1
                                onCommand(EditorCommand.SplitParagraphAt(blockIndex, splitAt))
                                return@BasicTextField
                            }
                            tfv = next
                            onCommand(
                                EditorCommand.UpdateParagraphText(
                                    blockIndex = blockIndex,
                                    newText = newText,
                                    newCursorOffset = next.selection.start,
                                    selectionEndOffset = next.selection.end
                                )
                            )
                        } else {
                            tfv = next
                            onSelectionChange(
                                DocSelection(
                                    DocPosition(blockIndex, next.selection.start),
                                    DocPosition(blockIndex, next.selection.end)
                                )
                            )
                        }
                    },
                    textStyle = TextStyle(
                        fontSize = baseFontSize.sp,
                        lineHeight = lineHeight,
                        textAlign = textAlign,
                        color = paperTextColor
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused && !isFocusedBlock) {
                                onSelectionChange(
                                    DocSelection(
                                        DocPosition(blockIndex, tfv.selection.start),
                                        DocPosition(blockIndex, tfv.selection.end)
                                    )
                                )
                            }
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when {
                                event.key == Key.Backspace && tfv.selection.collapsed && tfv.selection.start == 0 -> {
                                    onCommand(EditorCommand.MergeWithPreviousParagraph(blockIndex))
                                    true
                                }
                                event.key == Key.Enter && !event.isShiftPressed -> {
                                    onCommand(EditorCommand.SplitParagraphAt(blockIndex, tfv.selection.start))
                                    true
                                }
                                event.key == Key.Tab -> {
                                    onCommand(EditorCommand.IndentParagraph(blockIndex, if (event.isShiftPressed) -1 else 1))
                                    true
                                }
                                event.isCtrlPressed && event.key == Key.B -> {
                                    onCommand(EditorCommand.ToggleBold(selection))
                                    true
                                }
                                event.isCtrlPressed && event.key == Key.I -> {
                                    onCommand(EditorCommand.ToggleItalic(selection))
                                    true
                                }
                                event.isCtrlPressed && event.key == Key.U -> {
                                    onCommand(EditorCommand.ToggleUnderline(selection))
                                    true
                                }
                                event.isCtrlPressed && event.key == Key.Z && event.isShiftPressed -> {
                                    onRedo(); true
                                }
                                event.isCtrlPressed && event.key == Key.Z -> {
                                    onUndo(); true
                                }
                                event.isCtrlPressed && event.key == Key.Y -> {
                                    onRedo(); true
                                }
                                event.isCtrlPressed && event.key == Key.S -> {
                                    onShortcutSave(); true
                                }
                                event.isCtrlPressed && event.key == Key.F -> {
                                    onShortcutFind(); true
                                }
                                event.isCtrlPressed && event.key == Key.P -> {
                                    onShortcutPrint(); true
                                }
                                event.isCtrlPressed && event.key == Key.Equals -> {
                                    onShortcutZoom(0.15f); true
                                }
                                event.isCtrlPressed && event.key == Key.Minus -> {
                                    onShortcutZoom(-0.15f); true
                                }
                                else -> false
                            }
                        }
                )
            }
        }
    }
}

private fun buildParagraphAnnotatedString(
    paragraph: Paragraph,
    styleSheet: StyleSheet,
    defaultColor: Color,
    searchMatches: List<SearchMatch>,
    blockIndex: Int,
    searchHighlightColor: Color
): AnnotatedString = buildAnnotatedString {
    for (run in paragraph.runs) {
        val resolved = StyleResolver.resolveCharProps(run.props, paragraph.props.styleId, styleSheet)
        val start = length
        val display = if (resolved.allCaps == true) run.text.uppercase() else run.text
        append(display)
        val end = length
        if (end > start) {
            val decorations = buildList {
                if (resolved.underline != null && resolved.underline != Underline.NONE) add(TextDecoration.Underline)
                if (resolved.strike == true) add(TextDecoration.LineThrough)
            }
            val decoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations)
            val family = resolved.font?.let { mapFontFamily(it) }
            val color = resolved.colorRgb?.let { it.toComposeColor() } ?: defaultColor
            val bg = resolved.highlight?.takeIf { it != HighlightColor.NONE }?.let { Color(it.argb) }
                ?: resolved.shadingRgb?.let { it.toComposeColor() }
                ?: Color.Unspecified
            val shift = when (resolved.vertAlign) {
                VertAlign.SUPERSCRIPT -> BaselineShift.Superscript
                VertAlign.SUBSCRIPT -> BaselineShift.Subscript
                else -> null
            }
            val sizeSp = resolved.sizePt?.let {
                if (resolved.vertAlign == VertAlign.SUPERSCRIPT || resolved.vertAlign == VertAlign.SUBSCRIPT) (it * 0.75f).sp
                else it.sp
            } ?: TextStyle.Default.fontSize

            addStyle(
                SpanStyle(
                    color = color,
                    background = bg,
                    fontWeight = if (resolved.bold == true) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (resolved.italic == true) FontStyle.Italic else FontStyle.Normal,
                    fontFamily = family,
                    fontSize = sizeSp,
                    textDecoration = decoration,
                    baselineShift = shift
                ),
                start,
                end
            )
            run.hyperlinkUrl?.let { url ->
                addStringAnnotation("URL", url, start, end)
            }
        }
    }
    for (m in searchMatches) {
        if (m.blockIndex == blockIndex && m.startOffset >= 0 && m.endOffset <= length) {
            addStyle(
                SpanStyle(background = searchHighlightColor, color = defaultColor),
                m.startOffset,
                m.endOffset
            )
        }
    }
}

fun mapFontFamily(name: String): FontFamily = when {
    name.contains("mono", true) || name.contains("courier", true) || name.contains("consolas", true) -> FontFamily.Monospace
    name.contains("serif", true) || name.contains("times", true) || name.contains("georgia", true) -> FontFamily.Serif
    name.contains("cursive", true) || name.contains("script", true) -> FontFamily.Cursive
    else -> FontFamily.SansSerif
}
