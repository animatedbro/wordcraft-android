package com.artcraft.wordcraft.ui.editor

import com.artcraft.wordcraft.editor.EditorCommand

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.automirrored.outlined.Toc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material3.ElevatedCard
import androidx.compose.runtime.Composable
import androidx.lifecycle.repeatOnLifecycle
import com.artcraft.wordcraft.ui.theme.WordCraftMotion
import com.artcraft.wordcraft.ui.theme.WordCraftSpacing
import com.artcraft.wordcraft.ui.theme.WordCraftThemeTokens
import com.artcraft.wordcraft.ui.theme.rememberReducedMotionEnabled
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artcraft.wordcraft.R
import com.artcraft.wordcraft.data.prefs.ThemeMode
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.render.WordCraftPrintAdapter
import com.artcraft.wordcraft.ui.components.OutlineDrawerContent
import com.artcraft.wordcraft.ui.components.ShortcutsHelpDialog
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    widthSizeClass: WindowWidthSizeClass,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val title by viewModel.title.collectAsStateWithLifecycle()
    val document by viewModel.document.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val charProps by viewModel.resolvedCharProps.collectAsStateWithLifecycle()
    val paraProps by viewModel.resolvedParaProps.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val isEditMode by viewModel.isEditMode.collectAsStateWithLifecycle()
    val isPrintLayout by viewModel.isPrintLayout.collectAsStateWithLifecycle()
    val zoom by viewModel.zoom.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val activeTableCell by viewModel.activeTableCell.collectAsStateWithLifecycle()
    val activeImageIdx by viewModel.activeImageBlockIndex.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotionEnabled()

    val showFindBar by viewModel.showFindBar.collectAsStateWithLifecycle()
    val findQuery by viewModel.findQuery.collectAsStateWithLifecycle()
    val replaceQuery by viewModel.replaceQuery.collectAsStateWithLifecycle()
    val matchCase by viewModel.matchCase.collectAsStateWithLifecycle()
    val wholeWord by viewModel.wholeWord.collectAsStateWithLifecycle()
    val searchMatches by viewModel.searchMatches.collectAsStateWithLifecycle()
    val activeMatchIdx by viewModel.activeMatchIndex.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showShortcutsDialog by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var showPermissionRevokedDialog by remember { mutableStateOf(false) }

    DisposableEffect(settings.keepScreenOn, isEditMode) {
        view.keepScreenOn = settings.keepScreenOn && isEditMode
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushAutosaveOnPause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(listState.firstVisibleItemIndex) {
        viewModel.updateScrollIndex(listState.firstVisibleItemIndex)
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is EditorUiEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                    is EditorUiEffect.PermissionRevoked -> showPermissionRevokedDialog = true
                    is EditorUiEffect.ShareDocument -> {
                        val mime = if (effect.asPdf) {
                            "application/pdf"
                        } else {
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = mime
                            putExtra(Intent.EXTRA_STREAM, effect.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, effect.title))
                    }
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.insertImageFromUri(uri)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            viewModel.insertImageFromUri(uri)
        }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { uri ->
        if (uri != null) {
            viewModel.saveAsUri(uri)
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPdf(uri) { ok ->
                scope.launch {
                    snackbarHostState.showSnackbar(if (ok) "PDF exported" else "PDF export failed")
                }
            }
        }
    }

    val exportTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportText(uri, asMarkdown = false) { ok ->
                scope.launch { snackbarHostState.showSnackbar(if (ok) "Plain text exported" else "Export failed") }
            }
        }
    }

    val exportMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            viewModel.exportText(uri, asMarkdown = true) { ok ->
                scope.launch { snackbarHostState.showSnackbar(if (ok) "Markdown exported" else "Export failed") }
            }
        }
    }

    fun triggerPrint() {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        printManager.print(title, WordCraftPrintAdapter(title, document), null)
    }

    fun handleBack() {
        if (saveStatus == SaveStatus.UNSAVED) {
            showUnsavedDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = true) {
        handleBack()
    }

    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val useWhitePaper = !isDark || settings.paperWhiteInDark
    val extendedColors = WordCraftThemeTokens.colors
    val paperBg = if (useWhitePaper) extendedColors.paperSurface else MaterialTheme.colorScheme.surface
    val paperFg = if (useWhitePaper) extendedColors.paperOnSurface else MaterialTheme.colorScheme.onSurface
    val isExpanded = widthSizeClass != WindowWidthSizeClass.Compact

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            val outline = remember(document, drawerState.isOpen) { viewModel.computeOutline() }
            val pages = remember(document, drawerState.isOpen) { viewModel.computePages() }
            OutlineDrawerContent(
                outline = outline,
                pageCount = pages.size,
                onSelectBlock = { idx ->
                    scope.launch {
                        drawerState.close()
                        listState.animateScrollToItem(idx)
                    }
                },
                onJumpToPage = { pageNum ->
                    scope.launch {
                        drawerState.close()
                        val targetBlock = pages.getOrNull(pageNum - 1)?.blockIndices?.firstOrNull() ?: 0
                        listState.animateScrollToItem(if (isPrintLayout) pageNum - 1 else targetBlock)
                    }
                }
            )
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = ::handleBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = when (saveStatus) {
                                    SaveStatus.SAVED -> stringResource(R.string.status_saved)
                                    SaveStatus.SAVING -> stringResource(R.string.status_saving)
                                    SaveStatus.UNSAVED -> stringResource(R.string.status_unsaved)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (saveStatus == SaveStatus.UNSAVED)
                                    MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.AutoMirrored.Outlined.Toc, contentDescription = stringResource(R.string.cd_outline))
                        }
                        IconButton(onClick = { viewModel.toggleFindBar(!showFindBar) }) {
                            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_find))
                        }
                        IconButton(onClick = { viewModel.setEditMode(!isEditMode) }) {
                            Icon(
                                if (isEditMode) Icons.Default.Check else Icons.Default.Edit,
                                contentDescription = stringResource(if (isEditMode) R.string.mode_read else R.string.mode_edit)
                            )
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_save)) },
                                    leadingIcon = { Icon(Icons.Default.Save, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (viewModel.uriString.value == null) {
                                            saveAsLauncher.launch("$title.docx")
                                        } else {
                                            viewModel.saveNow()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_save_as)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        saveAsLauncher.launch("$title.docx")
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (isPrintLayout) R.string.layout_reflow else R.string.layout_print
                                            )
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.togglePrintLayout()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sheet_page_setup_title)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.openSheet(EditorSheet.PAGE_SETUP)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_export_pdf)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        exportPdfLauncher.launch("$title.pdf")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_export_md)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        exportMdLauncher.launch("$title.md")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_export_txt)) },
                                    onClick = {
                                        showOverflowMenu = false
                                        exportTxtLauncher.launch("$title.txt")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_print)) },
                                    leadingIcon = { Icon(Icons.Default.Print, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        triggerPrint()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_share)) },
                                    leadingIcon = { Icon(Icons.Default.Share, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.shareDocument(asPdf = false)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sheet_stats_title)) },
                                    leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.openSheet(EditorSheet.STATS)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Keyboard Shortcuts") },
                                    leadingIcon = { Icon(Icons.Outlined.Keyboard, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showShortcutsDialog = true
                                    }
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (!isEditMode) {
                    FloatingActionButton(onClick = { viewModel.setEditMode(true) }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.mode_edit))
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                return@Scaffold
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                AnimatedVisibility(
                    visible = showFindBar,
                    enter = WordCraftMotion.barEnter(reducedMotion, fromBottom = false),
                    exit = WordCraftMotion.barExit(reducedMotion, toBottom = false)
                ) {
                    FindReplaceBar(
                        findQuery = findQuery,
                        replaceQuery = replaceQuery,
                        matchCase = matchCase,
                        wholeWord = wholeWord,
                        matchCount = searchMatches.size,
                        activeMatchIndex = activeMatchIdx,
                        onFindChange = viewModel::setFindQuery,
                        onReplaceChange = viewModel::setReplaceQuery,
                        onToggleMatchCase = viewModel::toggleMatchCase,
                        onToggleWholeWord = viewModel::toggleWholeWord,
                        onPrevMatch = viewModel::prevMatch,
                        onNextMatch = viewModel::nextMatch,
                        onReplaceCurrent = viewModel::replaceCurrent,
                        onReplaceAll = viewModel::replaceAll,
                        onClose = { viewModel.toggleFindBar(false) }
                    )
                }

                AnimatedVisibility(
                    visible = isEditMode && isExpanded,
                    enter = WordCraftMotion.barEnter(reducedMotion, fromBottom = false),
                    exit = WordCraftMotion.barExit(reducedMotion, toBottom = false)
                ) {
                    FormattingToolbar(
                        selection = selection,
                        charProps = charProps,
                        paraProps = paraProps,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onCommand = viewModel::execute,
                        onOpenSheet = viewModel::openSheet
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoomChange, _ ->
                                if (zoomChange != 1f) {
                                    viewModel.setZoom(zoom * zoomChange)
                                }
                            }
                        }
                ) {
                    if (isPrintLayout) {
                        PrintLayoutView(
                            document = document,
                            listState = listState,
                            isEditMode = isEditMode,
                            selection = selection,
                            activeTableCell = activeTableCell,
                            zoom = zoom,
                            paperColor = paperBg,
                            paperTextColor = paperFg,
                            searchMatches = searchMatches,
                            onCommand = viewModel::execute,
                            onSelectionChange = viewModel::updateSelection,
                            onTapInReadMode = { viewModel.setEditMode(true) },
                            onHyperlinkTap = { url ->
                                scope.launch {
                                    val res = snackbarHostState.showSnackbar(
                                        message = "Link: $url",
                                        actionLabel = "Open",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (res == SnackbarResult.ActionPerformed) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                }
                            },
                            onSelectTableCell = viewModel::selectTableCell,
                            onOpenTableSheet = { viewModel.openSheet(EditorSheet.TABLE) },
                            onSelectImageBlock = viewModel::selectImageBlock,
                            onShortcutSave = {
                                if (viewModel.uriString.value == null) saveAsLauncher.launch("$title.docx")
                                else viewModel.saveNow()
                            },
                            onShortcutFind = { viewModel.toggleFindBar(true) },
                            onShortcutPrint = ::triggerPrint,
                            onShortcutZoom = { delta -> viewModel.setZoom(zoom + delta) },
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo
                        )
                    } else {
                        val counters = IntArray(9)
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(paperBg),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            itemsIndexed(document.body, key = { _, block -> block.id }, contentType = { _, block -> block::class.simpleName ?: "block" }) { idx, block ->
                                when (block) {
                                    is Block.ParagraphBlock -> {
                                        val num = block.paragraph.props.numbering
                                        val label = if (num != null) {
                                            val lvl = num.level.coerceIn(0, 8)
                                            counters[lvl]++
                                            for (i in (lvl + 1)..8) counters[i] = 0
                                            document.numbering.formatLabel(num.numId, lvl, counters)
                                        } else {
                                            null
                                        }
                                        ParagraphBlockEditor(
                                            blockIndex = idx,
                                            paragraph = block.paragraph,
                                            listLabel = label,
                                            styleSheet = document.styles,
                                            isEditMode = isEditMode,
                                            isFocusedBlock = selection.start.blockIndex == idx,
                                            selection = selection,
                                            zoom = zoom,
                                            paperTextColor = paperFg,
                                            searchMatches = searchMatches,
                                            onCommand = viewModel::execute,
                                            onSelectionChange = viewModel::updateSelection,
                                            onTapInReadMode = { viewModel.setEditMode(true) },
                                            onHyperlinkTap = { url ->
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Link: $url",
                                                        actionLabel = "Open",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        runCatching {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                        }
                                                    }
                                                }
                                            },
                                            onShortcutSave = {
                                                if (viewModel.uriString.value == null) saveAsLauncher.launch("$title.docx")
                                                else viewModel.saveNow()
                                            },
                                            onShortcutFind = { viewModel.toggleFindBar(true) },
                                            onShortcutPrint = ::triggerPrint,
                                            onShortcutZoom = { delta -> viewModel.setZoom(zoom + delta) },
                                            onUndo = viewModel::undo,
                                            onRedo = viewModel::redo
                                        )
                                    }
                                    is Block.TableBlock -> {
                                        TableBlockEditor(
                                            blockIndex = idx,
                                            table = block.table,
                                            isEditMode = isEditMode,
                                            activeCell = activeTableCell,
                                            zoom = zoom,
                                            paperTextColor = paperFg,
                                            onCommand = viewModel::execute,
                                            onSelectCell = { r, c -> viewModel.selectTableCell(idx, r, c) },
                                            onOpenTableSheet = { viewModel.openSheet(EditorSheet.TABLE) }
                                        )
                                    }
                                    is Block.ImageBlock -> {
                                        ImageBlockView(
                                            block = block,
                                            mediaBytes = document.media[block.mediaKey],
                                            isEditMode = isEditMode,
                                            zoom = zoom,
                                            onClick = { viewModel.selectImageBlock(idx) }
                                        )
                                    }
                                    is Block.HorizontalRuleBlock -> {
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                                    }
                                    is Block.PageBreakBlock -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = "Page Break",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isEditMode && !selection.isCollapsed,
                    enter = WordCraftMotion.barEnter(reducedMotion, fromBottom = true),
                    exit = WordCraftMotion.barExit(reducedMotion, toBottom = true)
                ) {
                    ContextualSelectionBar(
                        onBold = { viewModel.execute(EditorCommand.ToggleBold(selection)) },
                        onItalic = { viewModel.execute(EditorCommand.ToggleItalic(selection)) },
                        onLink = { viewModel.openSheet(EditorSheet.HYPERLINK) },
                        onClearFormatting = {
                            viewModel.execute(EditorCommand.SetTextColor(selection, null))
                            viewModel.execute(EditorCommand.SetHighlight(selection, com.artcraft.wordcraft.model.HighlightColor.NONE))
                        }
                    )
                }

                AnimatedVisibility(
                    visible = isEditMode && !isExpanded,
                    enter = WordCraftMotion.barEnter(reducedMotion, fromBottom = true),
                    exit = WordCraftMotion.barExit(reducedMotion, toBottom = true)
                ) {
                    FormattingToolbar(
                        selection = selection,
                        charProps = charProps,
                        paraProps = paraProps,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onCommand = viewModel::execute,
                        onOpenSheet = viewModel::openSheet
                    )
                }
            }
        }
    }

    EditorBottomSheets(
        activeSheet = activeSheet,
        document = document,
        selection = selection,
        charProps = charProps,
        paraProps = paraProps,
        activeTableCell = activeTableCell,
        activeImageIndex = activeImageIdx,
        measurementUnit = settings.measurementUnit,
        stats = remember(document, activeSheet) { viewModel.computeStats() },
        onCommand = viewModel::execute,
        onPickPhoto = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onTakePhoto = {
            val camDir = File(context.cacheDir, "camera").apply { mkdirs() }
            val photoFile = File(camDir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            cameraUri = uri
            takePictureLauncher.launch(uri)
        },
        onDismiss = viewModel::closeSheet
    )

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text(stringResource(R.string.unsaved_exit_title)) },
            text = { Text(stringResource(R.string.unsaved_exit_message, title)) },
            confirmButton = {
                TextButton(onClick = {
                    showUnsavedDialog = false
                    if (viewModel.uriString.value == null) {
                        saveAsLauncher.launch("$title.docx")
                    } else {
                        viewModel.saveNow { ok ->
                            if (ok) onNavigateBack()
                        }
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showUnsavedDialog = false
                        viewModel.discardAndClearAutosave()
                        onNavigateBack()
                    }) { Text(stringResource(R.string.action_discard)) }
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = { showUnsavedDialog = false }) {
                        Text(stringResource(R.string.action_keep_editing))
                    }
                }
            }
        )
    }

    if (showPermissionRevokedDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionRevokedDialog = false },
            title = { Text(stringResource(R.string.action_save_as)) },
            text = { Text(stringResource(R.string.permission_revoked_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionRevokedDialog = false
                    saveAsLauncher.launch("$title.docx")
                }) { Text(stringResource(R.string.action_save_as)) }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionRevokedDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showShortcutsDialog) {
        ShortcutsHelpDialog(onDismiss = { showShortcutsDialog = false })
    }
}

@Composable
private fun ContextualSelectionBar(
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onLink: () -> Unit,
    onClearFormatting: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = WordCraftSpacing.md, vertical = WordCraftSpacing.xs),
        contentAlignment = Alignment.Center
    ) {
        ElevatedCard(shape = MaterialTheme.shapes.extraLarge) {
            Row(
                modifier = Modifier.padding(horizontal = WordCraftSpacing.sm, vertical = WordCraftSpacing.xxs),
                horizontalArrangement = Arrangement.spacedBy(WordCraftSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBold) {
                    Icon(Icons.Default.FormatBold, contentDescription = stringResource(R.string.cd_bold))
                }
                IconButton(onClick = onItalic) {
                    Icon(Icons.Default.FormatItalic, contentDescription = stringResource(R.string.cd_italic))
                }
                IconButton(onClick = onLink) {
                    Icon(Icons.Default.Link, contentDescription = stringResource(R.string.action_insert_link))
                }
                IconButton(onClick = onClearFormatting) {
                    Icon(Icons.Default.FormatClear, contentDescription = stringResource(R.string.cd_clear_formatting))
                }
            }
        }
    }
}
