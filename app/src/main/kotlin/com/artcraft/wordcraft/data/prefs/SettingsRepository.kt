package com.artcraft.wordcraft.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.artcraft.wordcraft.model.PageSizePreset
import com.artcraft.wordcraft.util.MeasurementUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wordcraft_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("Follow system"),
    LIGHT("Light"),
    DARK("Dark")
}

@Immutable
data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val paperWhiteInDark: Boolean = true,
    val defaultFont: String = "Calibri",
    val defaultFontSizePt: Float = 11f,
    val defaultPageSize: PageSizePreset = PageSizePreset.LETTER,
    val autosaveIntervalSec: Int = 2,
    val defaultPrintLayout: Boolean = false,
    val spellCheckEnabled: Boolean = true,
    val measurementUnit: MeasurementUnit = MeasurementUnit.INCHES,
    val keepScreenOn: Boolean = false
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PAPER_WHITE = booleanPreferencesKey("paper_white_in_dark")
        val DEFAULT_FONT = stringPreferencesKey("default_font")
        val DEFAULT_FONT_SIZE = floatPreferencesKey("default_font_size")
        val DEFAULT_PAGE_SIZE = stringPreferencesKey("default_page_size")
        val AUTOSAVE_SEC = intPreferencesKey("autosave_interval_sec")
        val DEFAULT_PRINT_LAYOUT = booleanPreferencesKey("default_print_layout")
        val SPELL_CHECK = booleanPreferencesKey("spell_check_enabled")
        val UNIT = stringPreferencesKey("measurement_unit")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                paperWhiteInDark = prefs[Keys.PAPER_WHITE] ?: true,
                defaultFont = prefs[Keys.DEFAULT_FONT] ?: "Calibri",
                defaultFontSizePt = prefs[Keys.DEFAULT_FONT_SIZE] ?: 11f,
                defaultPageSize = prefs[Keys.DEFAULT_PAGE_SIZE]?.let { runCatching { PageSizePreset.valueOf(it) }.getOrNull() } ?: PageSizePreset.LETTER,
                autosaveIntervalSec = (prefs[Keys.AUTOSAVE_SEC] ?: 2).coerceIn(1, 30),
                defaultPrintLayout = prefs[Keys.DEFAULT_PRINT_LAYOUT] ?: false,
                spellCheckEnabled = prefs[Keys.SPELL_CHECK] ?: true,
                measurementUnit = prefs[Keys.UNIT]?.let { runCatching { MeasurementUnit.valueOf(it) }.getOrNull() } ?: MeasurementUnit.INCHES,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false
            )
        }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updatePaperWhiteInDark(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PAPER_WHITE] = enabled }
    }

    suspend fun updateDefaultFont(font: String) {
        context.dataStore.edit { it[Keys.DEFAULT_FONT] = font }
    }

    suspend fun updateDefaultFontSize(sizePt: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_FONT_SIZE] = sizePt }
    }

    suspend fun updateDefaultPageSize(preset: PageSizePreset) {
        context.dataStore.edit { it[Keys.DEFAULT_PAGE_SIZE] = preset.name }
    }

    suspend fun updateAutosaveInterval(seconds: Int) {
        context.dataStore.edit { it[Keys.AUTOSAVE_SEC] = seconds.coerceIn(1, 30) }
    }

    suspend fun updateDefaultPrintLayout(printLayout: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_PRINT_LAYOUT] = printLayout }
    }

    suspend fun updateSpellCheck(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SPELL_CHECK] = enabled }
    }

    suspend fun updateMeasurementUnit(unit: MeasurementUnit) {
        context.dataStore.edit { it[Keys.UNIT] = unit.name }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }
}
