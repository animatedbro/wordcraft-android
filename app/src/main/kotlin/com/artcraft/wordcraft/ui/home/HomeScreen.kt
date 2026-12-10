package com.artcraft.wordcraft.ui.home

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.artcraft.wordcraft.R
import com.artcraft.wordcraft.data.db.RecentDocEntity
import com.artcraft.wordcraft.model.TemplateKind
import com.artcraft.wordcraft.ui.theme.WordCraftMotion
import com.artcraft.wordcraft.ui.theme.WordCraftSpacing
import com.artcraft.wordcraft.ui.theme.rememberReducedMotionEnabled
import com.artcraft.wordcraft.util.UnitConverter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    widthSizeClass: WindowWidthSizeClass,
    onOpenDocument: (docId: String, isNew: Boolean) -> Unit,
    onRecoverSession: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = rememberReducedMotionEnabled()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSearch by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<RecentDocEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var pendingPdfExportId by remember { mutableStateOf<String?>(null) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.openUri(uri)
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val id = pendingPdfExportId
        pendingPdfExportId = null
        if (uri != null && id != null) {
            viewModel.exportPdfForRecent(id, uri)
        }
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is HomeUiEffect.OpenDocument -> onOpenDocument(effect.docId, effect.startInEditMode)
                    is HomeUiEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                    is HomeUiEffect.ShareDocument -> {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                            putExtra(Intent.EXTRA_STREAM, effect.uri)
                            putExtra(Intent.EXTRA_SUBJECT, effect.title)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, effect.title))
                    }
                }
            }
        }
    }

    val isWide = widthSizeClass != WindowWidthSizeClass.Compact
    val launchOpenDocument = {
        openDocLauncher.launch(
            arrayOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "text/plain",
                "text/markdown"
            )
        )
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (isWide) {
            HomeNavigationRail(
                onNewDocument = { showTemplatesSheet = true },
                onOpenFile = launchOpenDocument,
                onOpenSettings = onOpenSettings
            )
            VerticalDivider(modifier = Modifier.fillMaxHeight())
        }

        Scaffold(
            modifier = Modifier.weight(1f),
            topBar = {
                TopAppBar(
                    title = {
                        AnimatedVisibility(
                            visible = showSearch,
                            enter = WordCraftMotion.barEnter(reducedMotion),
                            exit = WordCraftMotion.barExit(reducedMotion)
                        ) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = viewModel::setSearchQuery,
                                placeholder = { Text(stringResource(R.string.search_documents_hint)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (!showSearch) {
                            Text(
                                text = stringResource(R.string.app_name),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            if (showSearch) viewModel.setSearchQuery("")
                            showSearch = !showSearch
                        }) {
                            Icon(
                                imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = stringResource(R.string.search_documents_hint)
                            )
                        }
                        IconButton(onClick = viewModel::toggleSortOrder) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = if (uiState.sortOrder == SortOrder.DATE_DESC)
                                    stringResource(R.string.sort_by_name) else stringResource(R.string.sort_by_date)
                            )
                        }
                        if (!isWide) {
                            IconButton(onClick = launchOpenDocument) {
                                Icon(Icons.Outlined.FolderOpen, contentDescription = stringResource(R.string.open_file))
                            }
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings))
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (!isWide) {
                    ExtendedFloatingActionButton(
                        onClick = { showTemplatesSheet = true },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.new_document)) }
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            if (uiState.documents.isEmpty()) {
                EmptyDocumentsState(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    onOpenFile = launchOpenDocument,
                    onNewFromTemplate = { showTemplatesSheet = true }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = WordCraftSpacing.md, vertical = WordCraftSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.recent_documents),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = uiState.sortOrder.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (isWide) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 300.dp),
                            contentPadding = PaddingValues(
                                start = WordCraftSpacing.md,
                                end = WordCraftSpacing.md,
                                bottom = 96.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(WordCraftSpacing.sm + WordCraftSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(WordCraftSpacing.sm + WordCraftSpacing.xs)
                        ) {
                            items(
                                items = uiState.documents,
                                key = { it.id },
                                contentType = { "recent_doc_card" }
                            ) { doc ->
                                RecentDocumentCard(
                                    doc = doc,
                                    onClick = { onOpenDocument(doc.id, false) },
                                    onTogglePin = { viewModel.togglePin(doc) },
                                    onRename = {
                                        renameTarget = doc
                                        renameText = doc.title
                                    },
                                    onDuplicate = { viewModel.duplicate(doc.id) },
                                    onExportPdf = {
                                        pendingPdfExportId = doc.id
                                        exportPdfLauncher.launch("${doc.title}.pdf")
                                    },
                                    onShare = { viewModel.shareRecent(doc.id) },
                                    onRemove = { viewModel.remove(doc.id) }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = WordCraftSpacing.md,
                                end = WordCraftSpacing.md,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(WordCraftSpacing.sm)
                        ) {
                            items(
                                items = uiState.documents,
                                key = { it.id },
                                contentType = { "recent_doc_card" }
                            ) { doc ->
                                RecentDocumentCard(
                                    doc = doc,
                                    onClick = { onOpenDocument(doc.id, false) },
                                    onTogglePin = { viewModel.togglePin(doc) },
                                    onRename = {
                                        renameTarget = doc
                                        renameText = doc.title
                                    },
                                    onDuplicate = { viewModel.duplicate(doc.id) },
                                    onExportPdf = {
                                        pendingPdfExportId = doc.id
                                        exportPdfLauncher.launch("${doc.title}.pdf")
                                    },
                                    onShare = { viewModel.shareRecent(doc.id) },
                                    onRemove = { viewModel.remove(doc.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTemplatesSheet) {
        ModalBottomSheet(onDismissRequest = { showTemplatesSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = WordCraftSpacing.md, vertical = WordCraftSpacing.sm)) {
                Text(
                    text = stringResource(R.string.sheet_templates_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = WordCraftSpacing.sm + WordCraftSpacing.xs)
                )
                for (template in TemplateKind.entries) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = WordCraftSpacing.xs)
                            .clickable {
                                showTemplatesSheet = false
                                viewModel.createFromTemplate(template)
                            },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Row(
                            modifier = Modifier.padding(WordCraftSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(WordCraftSpacing.sm + WordCraftSpacing.xs))
                            Column {
                                Text(template.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    template.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(WordCraftSpacing.lg))
            }
        }
    }

    uiState.pendingRecovery?.let { meta ->
        AlertDialog(
            onDismissRequest = { viewModel.clearRecoveryBanner() },
            title = { Text(stringResource(R.string.recover_unsaved_title)) },
            text = { Text(stringResource(R.string.recover_unsaved_message, meta.title)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearRecoveryBanner()
                    onRecoverSession()
                }) {
                    Text(stringResource(R.string.action_recover))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.discardRecovery() }) {
                    Text(stringResource(R.string.action_discard))
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.action_rename)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rename(target.id, renameText)
                    renameTarget = null
                }) {
                    Text(stringResource(R.string.action_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun HomeNavigationRail(
    onNewDocument: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        modifier = modifier,
        header = {
            FloatingActionButton(
                onClick = onNewDocument,
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_document))
            }
        }
    ) {
        NavigationRailItem(
            selected = true,
            onClick = {},
            icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
            label = { Text(stringResource(R.string.recent_documents)) }
        )
        NavigationRailItem(
            selected = false,
            onClick = onOpenFile,
            icon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
            label = { Text(stringResource(R.string.open_file)) }
        )
        NavigationRailItem(
            selected = false,
            onClick = onOpenSettings,
            icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
            label = { Text(stringResource(R.string.settings)) }
        )
    }
}

@Composable
private fun EmptyDocumentsState(
    onOpenFile: () -> Unit,
    onNewFromTemplate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(WordCraftSpacing.xl)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_empty_documents),
                contentDescription = null,
                modifier = Modifier.size(120.dp)
            )
            Spacer(Modifier.height(WordCraftSpacing.md))
            Text(stringResource(R.string.empty_documents_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(WordCraftSpacing.xs))
            Text(
                stringResource(R.string.empty_documents_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(WordCraftSpacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(WordCraftSpacing.sm + WordCraftSpacing.xs)) {
                OutlinedButton(onClick = onOpenFile) {
                    Text(stringResource(R.string.open_file))
                }
                OutlinedButton(onClick = onNewFromTemplate) {
                    Text(stringResource(R.string.templates))
                }
            }
        }
    }
}

@Composable
private fun RecentDocumentCard(
    doc: RecentDocEntity,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExportPdf: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val relTime = remember(doc.lastModifiedMs) {
        DateUtils.getRelativeTimeSpanString(
            doc.lastModifiedMs,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier.padding(WordCraftSpacing.md),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(WordCraftSpacing.sm),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.padding(top = WordCraftSpacing.xxs)
            ) {
                Text(
                    text = doc.formatBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = WordCraftSpacing.sm, vertical = WordCraftSpacing.xs)
                )
            }
            Spacer(Modifier.width(WordCraftSpacing.sm + WordCraftSpacing.xs))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (doc.isPinned) {
                        Spacer(Modifier.width(WordCraftSpacing.xs))
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = stringResource(R.string.action_pin),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (doc.previewText.isNotBlank()) {
                    Spacer(Modifier.height(WordCraftSpacing.xs))
                    Text(
                        text = doc.previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(WordCraftSpacing.xs + WordCraftSpacing.xxs))
                Text(
                    text = "$relTime  •  ${UnitConverter.formatFileSize(doc.fileSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (doc.isPinned) R.string.action_unpin else R.string.action_pin)) },
                        leadingIcon = {
                            Icon(if (doc.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin, null)
                        },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename)) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_duplicate)) },
                        onClick = { menuExpanded = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_share)) },
                        onClick = { menuExpanded = false; onShare() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_export_pdf)) },
                        onClick = { menuExpanded = false; onExportPdf() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_remove_recent)) },
                        onClick = { menuExpanded = false; onRemove() }
                    )
                }
            }
        }
    }
}
