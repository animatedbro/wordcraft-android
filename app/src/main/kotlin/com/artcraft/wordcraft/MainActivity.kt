package com.artcraft.wordcraft

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.artcraft.wordcraft.data.prefs.UserSettings
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.ui.navigation.WordCraftNavGraph
import com.artcraft.wordcraft.ui.theme.WordCraftTheme
import com.artcraft.wordcraft.util.AppLogger
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var pendingDocId by mutableStateOf<String?>(null)
    private var pendingIsNew by mutableStateOf(false)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleIncomingIntent(intent)

        val container = (application as WordCraftApp).container

        setContent {
            val settings by container.settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = UserSettings())
            val windowSizeClass = calculateWindowSizeClass(this)

            WordCraftTheme(themeMode = settings.themeMode) {
                WordCraftNavGraph(
                    container = container,
                    widthSizeClass = windowSizeClass.widthSizeClass,
                    initialDocId = pendingDocId,
                    initialIsNew = pendingIsNew,
                    onConsumedInitialDoc = { pendingDocId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val container = (application as WordCraftApp).container
        when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> {
                val uri = intent.data ?: return
                lifecycleScope.launch {
                    runCatching { container.documentRepository.openUri(uri, takePersistable = false) }
                        .onSuccess { loaded ->
                            pendingIsNew = false
                            pendingDocId = loaded.docId
                        }
                        .onFailure { AppLogger.w("MainActivity", "Failed opening intent URI", it) }
                }
            }
            Intent.ACTION_SEND -> {
                val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (streamUri != null) {
                    lifecycleScope.launch {
                        runCatching { container.documentRepository.openUri(streamUri, takePersistable = false) }
                            .onSuccess { loaded ->
                                pendingIsNew = false
                                pendingDocId = loaded.docId
                            }
                            .onFailure { AppLogger.w("MainActivity", "Failed opening shared file", it) }
                    }
                } else {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (!sharedText.isNullOrBlank()) {
                        lifecycleScope.launch {
                            val doc = Document.fromPlainText(sharedText)
                            val loaded = container.documentRepository.createNewDocument(doc, "Shared Note")
                            pendingIsNew = true
                            pendingDocId = loaded.docId
                        }
                    }
                }
            }
        }
    }
}
