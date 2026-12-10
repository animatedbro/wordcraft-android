package com.artcraft.wordcraft.data.files

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.artcraft.wordcraft.data.db.RecentDocDao
import com.artcraft.wordcraft.data.db.RecentDocEntity
import com.artcraft.wordcraft.docx.DocxReader
import com.artcraft.wordcraft.docx.DocxWriter
import com.artcraft.wordcraft.docx.MarkdownFormat
import com.artcraft.wordcraft.docx.PlainTextFormat
import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.render.PdfExporter
import com.artcraft.wordcraft.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class LoadedDocument(
    val docId: String,
    val uriString: String?,
    val title: String,
    val formatBadge: String,
    val document: Document
)

class DocumentRepository(
    private val context: Context,
    private val recentDocDao: RecentDocDao
) {
    private val workingDir: File by lazy {
        File(context.filesDir, "working").apply { mkdirs() }
    }

    private val exportCacheDir: File by lazy {
        File(context.cacheDir, "exports").apply { mkdirs() }
    }

    fun observeRecentDocuments(): Flow<List<RecentDocEntity>> = recentDocDao.observeAll()

    suspend fun setPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        recentDocDao.setPinned(id, pinned)
    }

    suspend fun renameRecent(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        recentDocDao.rename(id, newTitle)
    }

    suspend fun removeRecent(id: String) = withContext(Dispatchers.IO) {
        val existing = recentDocDao.getById(id)
        existing?.workingFileName?.let { File(workingDir, it).delete() }
        recentDocDao.deleteById(id)
    }

    suspend fun duplicateRecent(id: String) = withContext(Dispatchers.IO) {
        val src = recentDocDao.getById(id) ?: return@withContext
        val doc = loadRecentDocument(src)?.document ?: return@withContext
        val newId = UUID.randomUUID().toString()
        val workingName = "$newId.docx"
        File(workingDir, workingName).outputStream().use { DocxWriter.write(doc, it) }
        val size = File(workingDir, workingName).length()
        recentDocDao.upsert(
            src.copy(
                id = newId,
                uriString = null,
                title = "${src.title} (Copy)",
                lastModifiedMs = System.currentTimeMillis(),
                fileSizeBytes = size,
                isPinned = false,
                workingFileName = workingName
            )
        )
    }

    suspend fun openUri(uri: Uri, takePersistable: Boolean = true): LoadedDocument = withContext(Dispatchers.IO) {
        if (takePersistable) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.onFailure {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }

        val (displayName, sizeBytes) = queryFileMeta(uri)
        val mime = context.contentResolver.getType(uri) ?: ""
        val lower = displayName.lowercase()
        val formatBadge = when {
            lower.endsWith(".md") || lower.endsWith(".markdown") || mime.contains("markdown") -> "MD"
            lower.endsWith(".txt") || mime == "text/plain" -> "TXT"
            else -> "DOCX"
        }

        val doc = context.contentResolver.openInputStream(uri)?.use { stream ->
            when (formatBadge) {
                "MD" -> MarkdownFormat.read(stream.bufferedReader().readText())
                "TXT" -> PlainTextFormat.read(stream.bufferedReader().readText())
                else -> DocxReader.read(stream)
            }
        } ?: throw IllegalStateException("Unable to open document stream.")

        val existing = recentDocDao.getByUri(uri.toString())
        val docId = existing?.id ?: UUID.randomUUID().toString()
        val workingName = "$docId.docx"
        File(workingDir, workingName).outputStream().use { DocxWriter.write(doc, it) }

        val title = displayName.substringBeforeLast('.').ifBlank { "Untitled Document" }
        val preview = extractPreview(doc)
        recentDocDao.upsert(
            RecentDocEntity(
                id = docId,
                uriString = uri.toString(),
                title = title,
                previewText = preview,
                formatBadge = formatBadge,
                fileSizeBytes = if (sizeBytes > 0) sizeBytes else File(workingDir, workingName).length(),
                lastModifiedMs = System.currentTimeMillis(),
                isPinned = existing?.isPinned ?: false,
                workingFileName = workingName
            )
        )

        LoadedDocument(docId, uri.toString(), title, formatBadge, doc)
    }

    suspend fun openRecentById(id: String): LoadedDocument? = withContext(Dispatchers.IO) {
        val entity = recentDocDao.getById(id) ?: return@withContext null
        loadRecentDocument(entity)
    }

    private suspend fun loadRecentDocument(entity: RecentDocEntity): LoadedDocument? {
        entity.uriString?.let { uriStr ->
            val uri = Uri.parse(uriStr)
            val fromUri = runCatching { openUri(uri, takePersistable = false) }.getOrNull()
            if (fromUri != null) return fromUri
        }
        val wf = entity.workingFileName?.let { File(workingDir, it) }
        if (wf != null && wf.exists()) {
            val doc = wf.inputStream().use { DocxReader.read(it) }
            return LoadedDocument(entity.id, entity.uriString, entity.title, entity.formatBadge, doc)
        }
        return null
    }

    suspend fun createNewDocument(doc: Document, title: String): LoadedDocument = withContext(Dispatchers.IO) {
        val docId = UUID.randomUUID().toString()
        val workingName = "$docId.docx"
        val file = File(workingDir, workingName)
        file.outputStream().use { DocxWriter.write(doc, it) }
        recentDocDao.upsert(
            RecentDocEntity(
                id = docId,
                uriString = null,
                title = title,
                previewText = extractPreview(doc),
                formatBadge = "DOCX",
                fileSizeBytes = file.length(),
                lastModifiedMs = System.currentTimeMillis(),
                isPinned = false,
                workingFileName = workingName
            )
        )
        LoadedDocument(docId, null, title, "DOCX", doc)
    }

    suspend fun saveDocument(
        docId: String,
        uriString: String?,
        title: String,
        doc: Document,
        formatBadge: String = "DOCX"
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val workingName = "$docId.docx"
            val workingFile = File(workingDir, workingName)
            workingFile.outputStream().use { DocxWriter.write(doc, it) }
            var savedSize = workingFile.length()

            if (!uriString.isNullOrBlank()) {
                val uri = Uri.parse(uriString)
                val outStream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: context.contentResolver.openOutputStream(uri)
                    ?: throw SecurityException("Write permission revoked or file moved.")
                outStream.use { out ->
                    when (formatBadge) {
                        "MD" -> out.write(MarkdownFormat.write(doc).toByteArray(Charsets.UTF_8))
                        "TXT" -> out.write(PlainTextFormat.write(doc).toByteArray(Charsets.UTF_8))
                        else -> DocxWriter.write(doc, out)
                    }
                }
                val (_, queriedSize) = queryFileMeta(uri)
                if (queriedSize > 0) savedSize = queriedSize
            }

            val existing = recentDocDao.getById(docId)
            recentDocDao.upsert(
                RecentDocEntity(
                    id = docId,
                    uriString = uriString,
                    title = title,
                    previewText = extractPreview(doc),
                    formatBadge = formatBadge,
                    fileSizeBytes = savedSize,
                    lastModifiedMs = System.currentTimeMillis(),
                    isPinned = existing?.isPinned ?: false,
                    workingFileName = workingName
                )
            )
            savedSize
        }.onFailure {
            AppLogger.w("DocumentRepo", "Failed saving document $docId", it)
        }
    }

    suspend fun exportPdfToUri(doc: Document, destUri: Uri) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(destUri)
            ?: throw IllegalStateException("Cannot open destination URI for PDF export.")
        out.use { PdfExporter.export(doc, it) }
    }

    suspend fun exportTextToUri(doc: Document, destUri: Uri, asMarkdown: Boolean) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(destUri)
            ?: throw IllegalStateException("Cannot open destination URI for export.")
        val content = if (asMarkdown) MarkdownFormat.write(doc) else PlainTextFormat.write(doc)
        out.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }

    suspend fun createShareUri(doc: Document, title: String, asPdf: Boolean): Uri = withContext(Dispatchers.IO) {
        val safeName = title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "Document" }
        val ext = if (asPdf) "pdf" else "docx"
        val file = File(exportCacheDir, "$safeName.$ext")
        file.outputStream().use { out ->
            if (asPdf) PdfExporter.export(doc, out) else DocxWriter.write(doc, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun decodeAndDownscaleImage(uri: Uri, maxDimPx: Int = 1600): Triple<ByteArray, Float, Float>? =
        withContext(Dispatchers.IO) {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return@withContext null

            var sample = 1
            while ((opts.outWidth / sample) > maxDimPx || (opts.outHeight / sample) > maxDimPx) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return@withContext null
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            val widthPt = 280f
            val heightPt = (widthPt * bmp.height / bmp.width.coerceAtLeast(1)).coerceIn(48f, 500f)
            bmp.recycle()
            Triple(out.toByteArray(), widthPt, heightPt)
        }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        exportCacheDir.listFiles()?.forEach { it.delete() }
    }

    private fun queryFileMeta(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Document.docx"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                        if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                    }
                }
        }
        return name to size
    }

    private fun extractPreview(doc: Document): String {
        for (block in doc.body) {
            if (block is Block.ParagraphBlock) {
                val txt = block.paragraph.plainText().trim()
                if (txt.isNotEmpty()) return txt.take(140)
            }
        }
        return ""
    }
}
