package com.artcraft.wordcraft.render

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import com.artcraft.wordcraft.model.Document
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream

class WordCraftPrintAdapter(
    private val documentName: String,
    private val document: Document
) : PrintDocumentAdapter() {

    private var cachedPdfBytes: ByteArray? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val out = ByteArrayOutputStream()
        PdfExporter.export(document, out)
        cachedPdfBytes = out.toByteArray()

        val pageCount = PagePaginator.paginate(document).size.coerceAtLeast(1)
        val info = PrintDocumentInfo.Builder("$documentName.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pageCount)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onWriteCancelled()
            return
        }
        val bytes = cachedPdfBytes ?: ByteArrayOutputStream().also { PdfExporter.export(document, it) }.toByteArray()
        FileOutputStream(destination.fileDescriptor).use { it.write(bytes) }
        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
    }
}
