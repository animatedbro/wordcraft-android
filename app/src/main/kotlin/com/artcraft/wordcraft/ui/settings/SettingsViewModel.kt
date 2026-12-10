package com.artcraft.wordcraft.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.artcraft.wordcraft.data.files.DocumentRepository
import com.artcraft.wordcraft.data.prefs.SettingsRepository
import com.artcraft.wordcraft.data.prefs.ThemeMode
import com.artcraft.wordcraft.data.prefs.UserSettings
import com.artcraft.wordcraft.model.PageSizePreset
import com.artcraft.wordcraft.util.MeasurementUnit
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsUiEffect {
    data object CacheCleared : SettingsUiEffect
}

class SettingsViewModel(
    private val settingsRepo: SettingsRepository,
    private val docRepo: DocumentRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private val _effects = Channel<SettingsUiEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsUiEffect> = _effects.receiveAsFlow()

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepo.updateThemeMode(mode) }
    fun setPaperWhiteInDark(enabled: Boolean) = viewModelScope.launch { settingsRepo.updatePaperWhiteInDark(enabled) }
    fun setDefaultFont(font: String) = viewModelScope.launch { settingsRepo.updateDefaultFont(font) }
    fun setDefaultFontSize(sizePt: Float) = viewModelScope.launch { settingsRepo.updateDefaultFontSize(sizePt) }
    fun setDefaultPageSize(preset: PageSizePreset) = viewModelScope.launch { settingsRepo.updateDefaultPageSize(preset) }
    fun setAutosaveInterval(sec: Int) = viewModelScope.launch { settingsRepo.updateAutosaveInterval(sec) }
    fun setDefaultPrintLayout(printLayout: Boolean) = viewModelScope.launch { settingsRepo.updateDefaultPrintLayout(printLayout) }
    fun setSpellCheck(enabled: Boolean) = viewModelScope.launch { settingsRepo.updateSpellCheck(enabled) }
    fun setMeasurementUnit(unit: MeasurementUnit) = viewModelScope.launch { settingsRepo.updateMeasurementUnit(unit) }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { settingsRepo.updateKeepScreenOn(enabled) }

    fun clearCache() = viewModelScope.launch {
        docRepo.clearCache()
        _effects.send(SettingsUiEffect.CacheCleared)
    }

    class Factory(
        private val settingsRepo: SettingsRepository,
        private val docRepo: DocumentRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(settingsRepo, docRepo) as T
    }
}
