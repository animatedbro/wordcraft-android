package com.artcraft.wordcraft.ui.editor

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.artcraft.wordcraft.data.files.AutosaveManager
import com.artcraft.wordcraft.data.files.AutosaveMetadata
import com.artcraft.wordcraft.data.files.DocumentRepository
import com.artcraft.wordcraft.data.prefs.SettingsRepository
import com.artcraft.wordcraft.data.prefs.UserSettings
import com.artcraft.wordcraft.editor.DocumentStats
import com.artcraft.wordcraft.editor.DocumentStatsCalculator
import com.artcraft.wordcraft.editor.EditorCommand
import com.artcraft.wordcraft.editor.EditorState
import com.artcraft.wordcraft.editor.FindReplaceEngine
import com.artcraft.wordcraft.editor.OutlineItem
import com.artcraft.wordcraft.editor.SearchMatch
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.CharProps
import com.artcraft.wordcraft.model.DocPosition
import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.ParaProps
import com.artcraft.wordcraft.render.PagePaginator
import com.artcraft.wordcraft.render.PageSlice
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SaveStatus {
    SAVED,
    SAVING,
    UNSAVED
}

enum class EditorSheet {
    NONE,
    FORMATTING,
    STYLES,
    PAGE_SETUP,
    INSERT,
    TABLE,
    STATS,
    HYPERLINK,
    IMAGE_EDIT
}

@Immutable
data class ActiveTableCell(
    val blockIndex: Int,
    val rowIndex: Int,
    val colIndex: Int
)

sealed interface EditorUiEffect {
    data class ShowMessage(val message: String) : EditorUiEffect
    data class ShareDocument(val uri: Uri, val title: String, val asPdf: Boolean) : EditorUiEffect
    data object PermissionRevoked : EditorUiEffect
}

class EditorViewModel(
    private val docRepo: DocumentRepository,
    private val settingsRepo: SettingsRepository,
    private val autosaveManager: AutosaveManager
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private var engine = EditorState()

    private val _docId = MutableStateFlow("")
    val docId: StateFlow<String> = _docId.asStateFlow()

    private val _uriString = MutableStateFlow<String?>(null)
    val uriString: StateFlow<String?> = _uriString.asStateFlow()

    private val _title = MutableStateFlow("Untitled Document")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _formatBadge = MutableStateFlow("DOCX")
    val formatBadge: StateFlow<String> = _formatBadge.asStateFlow()

    private val _document = MutableStateFlow(Document())
    val document: StateFlow<Document> = _document.asStateFlow()

    private val _selection = MutableStateFlow(DocSelection())
    val selection: StateFlow<DocSelection> = _selection.asStateFlow()

    private val _resolvedCharProps = MutableStateFlow(CharProps.EMPTY)
    val resolvedCharProps: StateFlow<CharProps> = _resolvedCharProps.asStateFlow()

    private val _resolvedParaProps = MutableStateFlow(ParaProps.EMPTY)
    val resolvedParaProps: StateFlow<ParaProps> = _resolvedParaProps.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _isEditMode = MutableStateFlow(false)
    val isEditMode: StateFlow<Boolean> = _isEditMode.asStateFlow()

    private val _isPrintLayout = MutableStateFlow(false)
    val isPrintLayout: StateFlow<Boolean> = _isPrintLayout.asStateFlow()

    private val _zoom = MutableStateFlow(1.0f)
    val zoom: StateFlow<Float> = _zoom.asStateFlow()

    private val _saveStatus = MutableStateFlow(SaveStatus.SAVED)
    val saveStatus: StateFlow<SaveStatus> = _saveStatus.asStateFlow()

    private val _activeSheet = MutableStateFlow(EditorSheet.NONE)
    val activeSheet: StateFlow<EditorSheet> = _activeSheet.asStateFlow()

    private val _activeTableCell = MutableStateFlow<ActiveTableCell?>(null)
    val activeTableCell: StateFlow<ActiveTableCell?> = _activeTableCell.asStateFlow()

    private val _activeImageBlockIndex = MutableStateFlow<Int?>(null)
    val activeImageBlockIndex: StateFlow<Int?> = _activeImageBlockIndex.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _effects = Channel<EditorUiEffect>(Channel.BUFFERED)
    val effects: Flow<EditorUiEffect> = _effects.receiveAsFlow()

    // Find & Replace
    private val _showFindBar = MutableStateFlow(false)
    val showFindBar: StateFlow<Boolean> = _showFindBar.asStateFlow()

    private val _findQuery = MutableStateFlow("")
    val findQuery: StateFlow<String> = _findQuery.asStateFlow()

    private val _replaceQuery = MutableStateFlow("")
    val replaceQuery: StateFlow<String> = _replaceQuery.asStateFlow()

    private val _matchCase = MutableStateFlow(false)
    val matchCase: StateFlow<Boolean> = _matchCase.asStateFlow()

    private val _wholeWord = MutableStateFlow(false)
    val wholeWord: StateFlow<Boolean> = _wholeWord.asStateFlow()

    private val _searchMatches = MutableStateFlow<List<SearchMatch>>(emptyList())
    val searchMatches: StateFlow<List<SearchMatch>> = _searchMatches.asStateFlow()

    private val _activeMatchIndex = MutableStateFlow(0)
    val activeMatchIndex: StateFlow<Int> = _activeMatchIndex.asStateFlow()

    private var autosaveJob: Job? = null
    private var scrollIndex: Int = 0

    fun loadDocument(docId: String, startInEditMode: Boolean) {
        if (_docId.value == docId && !_isLoading.value) return
        _isLoading.value = true
        viewModelScope.launch {
            _isPrintLayout.value = settings.value.defaultPrintLayout
            val loaded = docRepo.openRecentById(docId)
            if (loaded != null) {
                _docId.value = loaded.docId
                _uriString.value = loaded.uriString
                _title.value = loaded.title
                _formatBadge.value = loaded.formatBadge
                engine = EditorState(loaded.document)
                _isEditMode.value = startInEditMode
                _saveStatus.value = SaveStatus.SAVED
                syncFromEngine()
            } else {
                _effects.send(EditorUiEffect.ShowMessage("Could not load document."))
            }
            _isLoading.value = false
        }
    }

    fun loadRecoveredSession() {
        _isLoading.value = true
        viewModelScope.launch {
            val recovered = autosaveManager.loadRecovery()
            if (recovered != null) {
                _docId.value = recovered.metadata.docId
                _uriString.value = recovered.metadata.uriString
                _title.value = recovered.metadata.title
                _zoom.value = recovered.metadata.zoom
                _isPrintLayout.value = recovered.metadata.isPrintLayout
                val pos = DocPosition(recovered.metadata.cursorBlock, recovered.metadata.cursorOffset)
                engine = EditorState(recovered.document, DocSelection(pos, pos))
                _isEditMode.value = true
                _saveStatus.value = SaveStatus.UNSAVED
                syncFromEngine()
            } else {
                _effects.send(EditorUiEffect.ShowMessage("No recoverable session found."))
            }
            _isLoading.value = false
        }
    }

    fun execute(command: EditorCommand) {
        if (engine.execute(command)) {
            _saveStatus.value = SaveStatus.UNSAVED
            syncFromEngine()
            if (_showFindBar.value && _findQuery.value.isNotEmpty()) refreshSearchMatches()
            scheduleAutosave()
        }
    }

    fun updateSelection(newSelection: DocSelection) {
        engine.updateSelection(newSelection)
        syncSelectionOnly()
    }

    fun undo() {
        if (engine.undo()) {
            _saveStatus.value = SaveStatus.UNSAVED
            syncFromEngine()
            scheduleAutosave()
        }
    }

    fun redo() {
        if (engine.redo()) {
            _saveStatus.value = SaveStatus.UNSAVED
            syncFromEngine()
            scheduleAutosave()
        }
    }

    fun setEditMode(edit: Boolean) {
        _isEditMode.value = edit
    }

    fun togglePrintLayout() {
        val next = !_isPrintLayout.value
        _isPrintLayout.value = next
        viewModelScope.launch { settingsRepo.updateDefaultPrintLayout(next) }
    }

    fun setZoom(newZoom: Float) {
        _zoom.value = newZoom.coerceIn(0.25f, 4.0f)
    }

    fun resetZoom() {
        _zoom.value = 1.0f
    }

    fun updateScrollIndex(idx: Int) {
        scrollIndex = idx
    }

    fun openSheet(sheet: EditorSheet) {
        _activeSheet.value = sheet
    }

    fun closeSheet() {
        _activeSheet.value = EditorSheet.NONE
    }

    fun selectTableCell(blockIndex: Int, rowIndex: Int, colIndex: Int) {
        _activeTableCell.value = ActiveTableCell(blockIndex, rowIndex, colIndex)
    }

    fun selectImageBlock(blockIndex: Int) {
        _activeImageBlockIndex.value = blockIndex
        _activeSheet.value = EditorSheet.IMAGE_EDIT
    }



    // Find & Replace
    fun toggleFindBar(open: Boolean) {
        _showFindBar.value = open
        if (!open) {
            _searchMatches.value = emptyList()
        } else {
            refreshSearchMatches()
        }
    }

    fun setFindQuery(q: String) {
        _findQuery.value = q
        refreshSearchMatches()
    }

    fun setReplaceQuery(q: String) {
        _replaceQuery.value = q
    }

    fun toggleMatchCase() {
        _matchCase.value = !_matchCase.value
        refreshSearchMatches()
    }

    fun toggleWholeWord() {
        _wholeWord.value = !_wholeWord.value
        refreshSearchMatches()
    }

    fun nextMatch() {
        val list = _searchMatches.value
        if (list.isEmpty()) return
        val next = (_activeMatchIndex.value + 1) % list.size
        _activeMatchIndex.value = next
        jumpToMatch(list[next])
    }

    fun prevMatch() {
        val list = _searchMatches.value
        if (list.isEmpty()) return
        val prev = (_activeMatchIndex.value - 1 + list.size) % list.size
        _activeMatchIndex.value = prev
        jumpToMatch(list[prev])
    }

    fun replaceCurrent() {
        val list = _searchMatches.value
        val match = list.getOrNull(_activeMatchIndex.value) ?: return
        val updated = FindReplaceEngine.replaceMatch(_document.value, match, _replaceQuery.value)
        execute(EditorCommand.ReplaceWholeDocument(updated, DocPosition(match.blockIndex, match.startOffset)))
    }

    fun replaceAll() {
        val (updated, count) = FindReplaceEngine.replaceAll(
            _document.value,
            _findQuery.value,
            _replaceQuery.value,
            _matchCase.value,
            _wholeWord.value
        )
        if (count > 0) {
            execute(EditorCommand.ReplaceWholeDocument(updated))
        }
    }

    private fun refreshSearchMatches() {
        val matches = FindReplaceEngine.findAll(
            _document.value,
            _findQuery.value,
            _matchCase.value,
            _wholeWord.value
        )
        _searchMatches.value = matches
        _activeMatchIndex.value = 0
        matches.firstOrNull()?.let { jumpToMatch(it) }
    }

    private fun jumpToMatch(match: SearchMatch) {
        val sel = DocSelection(
            DocPosition(match.blockIndex, match.startOffset),
            DocPosition(match.blockIndex, match.endOffset)
        )
        updateSelection(sel)
    }

    fun computeStats(): DocumentStats = DocumentStatsCalculator.compute(_document.value)
    fun computeOutline(): List<OutlineItem> = DocumentStatsCalculator.extractOutline(_document.value)
    fun computePages(): List<PageSlice> = PagePaginator.paginate(_document.value)

    fun saveNow(onComplete: (Boolean) -> Unit = {}) {
        val id = _docId.value
        if (id.isEmpty()) {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _saveStatus.value = SaveStatus.SAVING
            val result = docRepo.saveDocument(
                docId = id,
                uriString = _uriString.value,
                title = _title.value,
                doc = _document.value,
                formatBadge = _formatBadge.value
            )
            result.onSuccess {
                _saveStatus.value = SaveStatus.SAVED
                autosaveManager.clearSnapshot()
                onComplete(true)
            }.onFailure { err ->
                _saveStatus.value = SaveStatus.UNSAVED
                if (err is SecurityException) {
                    _effects.send(EditorUiEffect.PermissionRevoked)
                } else {
                    _effects.send(EditorUiEffect.ShowMessage(err.message ?: "Save failed."))
                }
                onComplete(false)
            }
        }
    }

    fun saveAsUri(uri: Uri, newTitle: String? = null) {
        viewModelScope.launch {
            _saveStatus.value = SaveStatus.SAVING
            _uriString.value = uri.toString()
            if (!newTitle.isNullOrBlank()) _title.value = newTitle
            val result = docRepo.saveDocument(
                docId = _docId.value,
                uriString = uri.toString(),
                title = _title.value,
                doc = _document.value,
                formatBadge = "DOCX"
            )
            result.onSuccess {
                _formatBadge.value = "DOCX"
                _saveStatus.value = SaveStatus.SAVED
                // Permission restored via Save As
                autosaveManager.clearSnapshot()
            }.onFailure {
                _saveStatus.value = SaveStatus.UNSAVED
                _effects.send(EditorUiEffect.ShowMessage(it.message ?: "Save As failed."))
            }
        }
    }

    fun exportPdf(destUri: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching { docRepo.exportPdfToUri(_document.value, destUri) }
                .onSuccess { onDone(true) }
                .onFailure {
                    _effects.send(EditorUiEffect.ShowMessage(it.message ?: "PDF export failed."))
                    onDone(false)
                }
        }
    }

    fun exportText(destUri: Uri, asMarkdown: Boolean, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching { docRepo.exportTextToUri(_document.value, destUri, asMarkdown) }
                .onSuccess { onDone(true) }
                .onFailure {
                    _effects.send(EditorUiEffect.ShowMessage(it.message ?: "Export failed."))
                    onDone(false)
                }
        }
    }

    fun shareDocument(asPdf: Boolean) {
        viewModelScope.launch {
            runCatching { docRepo.createShareUri(_document.value, _title.value, asPdf) }
                .onSuccess { uri -> _effects.send(EditorUiEffect.ShareDocument(uri, _title.value, asPdf)) }
                .onFailure { _effects.send(EditorUiEffect.ShowMessage(it.message ?: "Share failed.")) }
        }
    }

    fun insertImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val decoded = docRepo.decodeAndDownscaleImage(uri)
            if (decoded == null) {
                _effects.send(EditorUiEffect.ShowMessage("Could not decode selected image."))
                return@launch
            }
            val (bytes, wPt, hPt) = decoded
            val key = _document.value.nextMediaKey("png")
            execute(
                EditorCommand.InsertImage(
                    afterBlockIndex = _selection.value.start.blockIndex,
                    mediaKey = key,
                    bytes = bytes,
                    widthPt = wPt,
                    heightPt = hPt
                )
            )
        }
    }

    fun flushAutosaveOnPause() {
        val id = _docId.value
        if (id.isEmpty()) return
        val dirty = _saveStatus.value != SaveStatus.SAVED
        viewModelScope.launch {
            autosaveManager.saveSnapshot(
                _document.value,
                AutosaveMetadata(
                    docId = id,
                    uriString = _uriString.value,
                    title = _title.value,
                    cursorBlock = _selection.value.start.blockIndex,
                    cursorOffset = _selection.value.start.offset,
                    scrollIndex = scrollIndex,
                    zoom = _zoom.value,
                    isPrintLayout = _isPrintLayout.value,
                    isDirty = dirty,
                    savedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun discardAndClearAutosave() {
        viewModelScope.launch {
            autosaveManager.clearSnapshot()
        }
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        val intervalMs = (settings.value.autosaveIntervalSec * 1000L).coerceAtLeast(1000L)
        autosaveJob = viewModelScope.launch {
            delay(intervalMs)
            val id = _docId.value
            if (id.isNotEmpty()) {
                autosaveManager.saveSnapshot(
                    _document.value,
                    AutosaveMetadata(
                        docId = id,
                        uriString = _uriString.value,
                        title = _title.value,
                        cursorBlock = _selection.value.start.blockIndex,
                        cursorOffset = _selection.value.start.offset,
                        scrollIndex = scrollIndex,
                        zoom = _zoom.value,
                        isPrintLayout = _isPrintLayout.value,
                        isDirty = true,
                        savedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private fun syncFromEngine() {
        _document.value = engine.document
        _canUndo.value = engine.canUndo
        _canRedo.value = engine.canRedo
        syncSelectionOnly()
    }

    private fun syncSelectionOnly() {
        _selection.value = engine.selection
        _resolvedCharProps.value = engine.currentResolvedCharProps()
        _resolvedParaProps.value = engine.currentResolvedParaProps()
    }

    class Factory(
        private val docRepo: DocumentRepository,
        private val settingsRepo: SettingsRepository,
        private val autosaveManager: AutosaveManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EditorViewModel(docRepo, settingsRepo, autosaveManager) as T
    }
}
