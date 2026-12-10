package com.artcraft.wordcraft.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.artcraft.wordcraft.BuildConfig
import com.artcraft.wordcraft.R
import com.artcraft.wordcraft.data.prefs.ThemeMode
import com.artcraft.wordcraft.model.PageSizePreset
import com.artcraft.wordcraft.util.MeasurementUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val clearedMsg = stringResource(R.string.setting_cache_cleared)

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    SettingsUiEffect.CacheCleared -> snackbarHostState.showSnackbar(clearedMsg)
                }
            }
        }
    }

    var showThemeDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showPageSizeDialog by remember { mutableStateOf(false) }
    var showUnitDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader("Appearance")
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_theme)) },
                supportingContent = { Text(settings.themeMode.label) },
                modifier = Modifier.clickable { showThemeDialog = true }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_paper_white)) },
                trailingContent = {
                    Switch(
                        checked = settings.paperWhiteInDark,
                        onCheckedChange = viewModel::setPaperWhiteInDark
                    )
                }
            )

            HorizontalDivider()
            SectionHeader("Document Defaults")
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_default_font)) },
                supportingContent = { Text(settings.defaultFont) },
                modifier = Modifier.clickable { showFontDialog = true }
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    "${stringResource(R.string.setting_default_font_size)}: ${settings.defaultFontSizePt.toInt()} pt",
                    style = MaterialTheme.typography.bodyLarge
                )
                Slider(
                    value = settings.defaultFontSizePt,
                    onValueChange = { viewModel.setDefaultFontSize(it.toInt().toFloat()) },
                    valueRange = 9f..18f,
                    steps = 8
                )
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_default_page_size)) },
                supportingContent = { Text(settings.defaultPageSize.displayName) },
                modifier = Modifier.clickable { showPageSizeDialog = true }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_units)) },
                supportingContent = { Text(settings.measurementUnit.label) },
                modifier = Modifier.clickable { showUnitDialog = true }
            )

            HorizontalDivider()
            SectionHeader("Editor & Reliability")
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_default_view)) },
                supportingContent = {
                    Text(if (settings.defaultPrintLayout) stringResource(R.string.layout_print) else stringResource(R.string.layout_reflow))
                },
                trailingContent = {
                    Switch(
                        checked = settings.defaultPrintLayout,
                        onCheckedChange = viewModel::setDefaultPrintLayout
                    )
                }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_spell_check)) },
                trailingContent = {
                    Switch(
                        checked = settings.spellCheckEnabled,
                        onCheckedChange = viewModel::setSpellCheck
                    )
                }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_keep_screen_on)) },
                trailingContent = {
                    Switch(
                        checked = settings.keepScreenOn,
                        onCheckedChange = viewModel::setKeepScreenOn
                    )
                }
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    "${stringResource(R.string.setting_autosave_interval)}: ${settings.autosaveIntervalSec}s",
                    style = MaterialTheme.typography.bodyLarge
                )
                Slider(
                    value = settings.autosaveIntervalSec.toFloat(),
                    onValueChange = { viewModel.setAutosaveInterval(it.toInt()) },
                    valueRange = 1f..10f,
                    steps = 8
                )
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_clear_cache)) },
                modifier = Modifier.clickable { viewModel.clearCache() }
            )

            HorizontalDivider()
            SectionHeader(stringResource(R.string.about))
            ListItem(
                headlineContent = { Text("WordCraft v${BuildConfig.VERSION_NAME}") },
                supportingContent = { Text(stringResource(R.string.about_description)) }
            )
            ListItem(
                headlineContent = { Text("Open-Source Licenses") },
                supportingContent = { Text("Jetpack Compose, AndroidX, Kotlin Coroutines, Material Icons") },
                modifier = Modifier.clickable { showLicensesDialog = true }
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showThemeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.setting_theme),
            options = ThemeMode.entries.map { it to it.label },
            selected = settings.themeMode,
            onSelect = {
                viewModel.setThemeMode(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showFontDialog) {
        val fonts = listOf("Calibri", "Sans Serif", "Georgia", "Times New Roman", "JetBrains Mono", "Cursive")
        SingleChoiceDialog(
            title = stringResource(R.string.setting_default_font),
            options = fonts.map { it to it },
            selected = settings.defaultFont,
            onSelect = {
                viewModel.setDefaultFont(it)
                showFontDialog = false
            },
            onDismiss = { showFontDialog = false }
        )
    }

    if (showPageSizeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.setting_default_page_size),
            options = PageSizePreset.entries.map { it to it.displayName },
            selected = settings.defaultPageSize,
            onSelect = {
                viewModel.setDefaultPageSize(it)
                showPageSizeDialog = false
            },
            onDismiss = { showPageSizeDialog = false }
        )
    }

    if (showUnitDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.setting_units),
            options = MeasurementUnit.entries.map { it to it.label },
            selected = settings.measurementUnit,
            onSelect = {
                viewModel.setMeasurementUnit(it)
                showUnitDialog = false
            },
            onDismiss = { showUnitDialog = false }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open-Source Licenses") },
            text = {
                Text(
                    "• WordCraft Desktop Reference Architecture — MIT / Apache-2.0\n" +
                        "• Jetpack Compose, AndroidX Room, DataStore, Navigation — Apache-2.0\n" +
                        "• Kotlin Standard Library & Coroutines — Apache-2.0\n" +
                        "• Material Design Icons — Apache-2.0"
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                for ((value, label) in options) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Text(label, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
