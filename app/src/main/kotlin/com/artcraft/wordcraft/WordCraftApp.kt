package com.artcraft.wordcraft

import android.app.Application
import com.artcraft.wordcraft.di.AppContainer

class WordCraftApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
