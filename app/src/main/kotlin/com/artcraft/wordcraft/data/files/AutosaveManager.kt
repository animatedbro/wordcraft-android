package com.artcraft.wordcraft.data.files

import android.content.Context
import com.artcraft.wordcraft.docx.DocxReader
import com.artcraft.wordcraft.docx.DocxWriter
import com.artcraft.wordcraft.model.Document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class AutosaveMetadata(
    val docId: String,
    val uriString: String?,
    val title: String,
    val cursorBlock: Int,
    val cursorOffset: Int,
    val scrollIndex: Int,
    val zoom: Float,
    val isPrintLayout: Boolean,
    val isDirty: Boolean,
    val savedAtMs: Long
)

data class RecoveredSession(
    val metadata: AutosaveMetadata,
    val document: Document
)

class AutosaveManager(private val context: Context) {
    private val dir: File by lazy {
        File(context.filesDir, "autosave").apply { mkdirs() }
    }

    private fun docFile(): File = File(dir, "current.docx")
    private fun metaFile(): File = File(dir, "current_meta.json")

    suspend fun saveSnapshot(doc: Document, meta: AutosaveMetadata) = withContext(Dispatchers.IO) {
        val tmpDoc = File(dir, "current.docx.tmp")
        tmpDoc.outputStream().use { out ->
            DocxWriter.write(doc, out)
        }
        tmpDoc.renameTo(docFile())

        val json = JSONObject().apply {
            put("docId", meta.docId)
            put("uriString", meta.uriString ?: "")
            put("title", meta.title)
            put("cursorBlock", meta.cursorBlock)
            put("cursorOffset", meta.cursorOffset)
            put("scrollIndex", meta.scrollIndex)
            put("zoom", meta.zoom.toDouble())
            put("isPrintLayout", meta.isPrintLayout)
            put("isDirty", meta.isDirty)
            put("savedAtMs", meta.savedAtMs)
        }
        val tmpMeta = File(dir, "current_meta.json.tmp")
        tmpMeta.writeText(json.toString())
        tmpMeta.renameTo(metaFile())
    }

    suspend fun checkPendingRecovery(): AutosaveMetadata? = withContext(Dispatchers.IO) {
        val mf = metaFile()
        val df = docFile()
        if (!mf.exists() || !df.exists()) return@withContext null
        runCatching {
            val json = JSONObject(mf.readText())
            val isDirty = json.optBoolean("isDirty", false)
            if (!isDirty) return@runCatching null
            AutosaveMetadata(
                docId = json.getString("docId"),
                uriString = json.optString("uriString").takeIf { it.isNotEmpty() },
                title = json.optString("title", "Untitled Document"),
                cursorBlock = json.optInt("cursorBlock", 0),
                cursorOffset = json.optInt("cursorOffset", 0),
                scrollIndex = json.optInt("scrollIndex", 0),
                zoom = json.optDouble("zoom", 1.0).toFloat(),
                isPrintLayout = json.optBoolean("isPrintLayout", false),
                isDirty = true,
                savedAtMs = json.optLong("savedAtMs", System.currentTimeMillis())
            )
        }.getOrNull()
    }

    suspend fun loadRecovery(): RecoveredSession? = withContext(Dispatchers.IO) {
        val meta = checkPendingRecovery() ?: return@withContext null
        val doc = docFile().inputStream().use { DocxReader.read(it) }
        RecoveredSession(meta, doc)
    }

    suspend fun clearSnapshot() = withContext(Dispatchers.IO) {
        docFile().delete()
        metaFile().delete()
    }
}
