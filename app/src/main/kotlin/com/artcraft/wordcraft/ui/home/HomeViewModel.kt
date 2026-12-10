package com.artcraft.wordcraft.ui.home

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.artcraft.wordcraft.data.db.RecentDocEntity
import com.artcraft.wordcraft.data.files.AutosaveManager
import com.artcraft.wordcraft.data.files.AutosaveMetadata
import com.artcraft.wordcraft.data.files.DocumentRepository
import com.artcraft.wordcraft.data.files.LoadedDocument
import com.artcraft.wordcraft.data.prefs.SettingsRepository
import com.artcraft.wordcraft.data.prefs.UserSettings
import com.artcraft.wordcraft.model.TemplateKind
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SortOrder(val label: String) {
    DATE_DESC("Date modified"),
    NAME_ASC("Name (A–Z)")
}

@Immutable
data class HomeUiState(
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.DATE_DESC,
    val documents: List<RecentDocEntity> = emptyList(),
    val pendingRecovery: AutosaveMetadata? = null,
    val settings: UserSettings = UserSettings()
)

sealed interface HomeUiEffect {
    data class OpenDocument(val docId: String, val startInEditMode: Boolean) : HomeUiEffect
    data class ShareDocument(val uri: Uri, val title: String) : HomeUiEffect
    data class ShowMessage(val message: String) : HomeUiEffect
}

class HomeViewModel(
    private val docRepo: DocumentRepository,
    private val settingsRepo: SettingsRepository,
    private val autosaveManager: AutosaveManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    private val pendingRecovery = MutableStateFlow<AutosaveMetadata?>(null)

    private val _effects = Channel<HomeUiEffect>(Channel.BUFFERED)
    val effects: Flow<HomeUiEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        docRepo.observeRecentDocuments(),
        searchQuery,
        sortOrder,
        pendingRecovery,
        settingsRepo.settingsFlow
    ) { docs, query, sort, recovery, userSettings ->
        val filtered = if (query.isBlank()) {
            docs
        } else {
            docs.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.previewText.contains(query, ignoreCase = true)
            }
        }
        val sorted = when (sort) {
            SortOrder.DATE_DESC -> filtered.sortedWith(
                compareByDescending<RecentDocEntity> { it.isPinned }
                    .thenByDescending { it.lastModifiedMs }
            )
            SortOrder.NAME_ASC -> filtered.sortedWith(
                compareByDescending<RecentDocEntity> { it.isPinned }
                    .thenBy { it.title.lowercase() }
            )
        }
        HomeUiState(
            searchQuery = query,
            sortOrder = sort,
            documents = sorted,
            pendingRecovery = recovery,
            settings = userSettings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    init {
        viewModelScope.launch {
            pendingRecovery.value = autosaveManager.checkPendingRecovery()
        }
    }

    fun setSearchQuery(q: String) {
        searchQuery.value = q
    }

    fun toggleSortOrder() {
        sortOrder.value = if (sortOrder.value == SortOrder.DATE_DESC) SortOrder.NAME_ASC else SortOrder.DATE_DESC
    }

    fun discardRecovery() = viewModelScope.launch {
        autosaveManager.clearSnapshot()
        pendingRecovery.value = null
    }

    fun clearRecoveryBanner() {
        pendingRecovery.value = null
    }

    fun createFromTemplate(kind: TemplateKind) = viewModelScope.launch {
        val s = uiState.value.settings
        val doc = kind.createDocument(s.defaultFont, s.defaultFontSizePt, s.defaultPageSize)
        val title = if (kind == TemplateKind.BLANK) "Untitled Document" else kind.title
        val loaded: LoadedDocument = docRepo.createNewDocument(doc, title)
        _effects.send(HomeUiEffect.OpenDocument(loaded.docId, startInEditMode = true))
    }

    fun openUri(uri: Uri) = viewModelScope.launch {
        runCatching { docRepo.openUri(uri) }
            .onSuccess { loaded ->
                _effects.send(HomeUiEffect.OpenDocument(loaded.docId, startInEditMode = false))
            }
            .onFailure { err ->
                _effects.send(HomeUiEffect.ShowMessage(err.message ?: "Unable to open file."))
            }
    }

    fun togglePin(doc: RecentDocEntity) = viewModelScope.launch {
        docRepo.setPinned(doc.id, !doc.isPinned)
    }

    fun rename(id: String, newTitle: String) = viewModelScope.launch {
        if (newTitle.isNotBlank()) {
            docRepo.renameRecent(id, newTitle.trim())
        }
    }

    fun duplicate(id: String) = viewModelScope.launch {
        docRepo.duplicateRecent(id)
    }

    fun remove(id: String) = viewModelScope.launch {
        docRepo.removeRecent(id)
    }

    fun exportPdfForRecent(id: String, destUri: Uri) = viewModelScope.launch {
        val loaded = docRepo.openRecentById(id)
        if (loaded == null) {
            _effects.send(HomeUiEffect.ShowMessage("Could not load document for PDF export."))
            return@launch
        }
        runCatching { docRepo.exportPdfToUri(loaded.document, destUri) }
            .onSuccess { _effects.send(HomeUiEffect.ShowMessage("Exported PDF successfully.")) }
            .onFailure { err ->
                _effects.send(HomeUiEffect.ShowMessage(err.message ?: "PDF export failed."))
            }
    }

    fun shareRecent(id: String) = viewModelScope.launch {
        val loaded = docRepo.openRecentById(id)
        if (loaded == null) {
            _effects.send(HomeUiEffect.ShowMessage("Could not load document for sharing."))
            return@launch
        }
        runCatching { docRepo.createShareUri(loaded.document, loaded.title, asPdf = false) }
            .onSuccess { uri -> _effects.send(HomeUiEffect.ShareDocument(uri, loaded.title)) }
            .onFailure { err -> _effects.send(HomeUiEffect.ShowMessage(err.message ?: "Share failed.")) }
    }

    class Factory(
        private val docRepo: DocumentRepository,
        private val settingsRepo: SettingsRepository,
        private val autosaveManager: AutosaveManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(docRepo, settingsRepo, autosaveManager) as T
    }
}
