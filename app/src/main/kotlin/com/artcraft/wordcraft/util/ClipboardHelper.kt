package com.artcraft.wordcraft.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.Html
import com.artcraft.wordcraft.model.TextRun
import com.artcraft.wordcraft.model.Underline

object ClipboardHelper {
    fun copyRuns(context: Context, runs: List<TextRun>) {
        val plain = runs.joinToString("") { it.text }
        val html = buildString {
            for (r in runs) {
                var chunk = Html.escapeHtml(r.text)
                if (r.props.bold == true) chunk = "<b>$chunk</b>"
                if (r.props.italic == true) chunk = "<i>$chunk</i>"
                if (r.props.underline != null && r.props.underline != Underline.NONE) chunk = "<u>$chunk</u>"
                if (r.props.strike == true) chunk = "<s>$chunk</s>"
                if (!r.hyperlinkUrl.isNullOrBlank()) chunk = "<a href=\"${Html.escapeHtml(r.hyperlinkUrl)}\">$chunk</a>"
                append(chunk)
            }
        }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newHtmlText("WordCraft", plain, html))
    }

    fun readPlainText(context: Context): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()
    }
}
