package com.artcraft.wordcraft.di

import android.content.Context
import com.artcraft.wordcraft.data.db.WordCraftDatabase
import com.artcraft.wordcraft.data.files.AutosaveManager
import com.artcraft.wordcraft.data.files.DocumentRepository
import com.artcraft.wordcraft.data.prefs.SettingsRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: WordCraftDatabase by lazy {
        WordCraftDatabase.build(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    val documentRepository: DocumentRepository by lazy {
        DocumentRepository(appContext, database.recentDocDao())
    }

    val autosaveManager: AutosaveManager by lazy {
        AutosaveManager(appContext)
    }
}
