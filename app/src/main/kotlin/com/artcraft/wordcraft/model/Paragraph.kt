package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

@Immutable
data class TextRun(
    val text: String,
    val props: CharProps = CharProps.EMPTY,
    val hyperlinkUrl: String? = null
)

@Immutable
data class Paragraph(
    val runs: List<TextRun> = listOf(TextRun("")),
    val props: ParaProps = ParaProps.EMPTY,
    val markProps: CharProps = CharProps.EMPTY
) {
    fun plainText(): String = buildString {
        for (run in runs) append(run.text)
    }

    val length: Int
        get() = runs.sumOf { it.text.length }

    fun charPropsAt(offset: Int): CharProps {
        if (runs.isEmpty()) return markProps
        var pos = 0
        for (run in runs) {
            val end = pos + run.text.length
            if (offset <= end) return run.props
            pos = end
        }
        return runs.last().props
    }

    fun normalized(): Paragraph {
        if (runs.isEmpty()) return copy(runs = listOf(TextRun("", markProps)))
        val merged = mutableListOf<TextRun>()
        for (run in runs) {
            if (run.text.isEmpty()) continue
            val last = merged.lastOrNull()
            if (last != null && last.props == run.props && last.hyperlinkUrl == run.hyperlinkUrl) {
                merged[merged.lastIndex] = last.copy(text = last.text + run.text)
            } else {
                merged.add(run)
            }
        }
        if (merged.isEmpty()) {
            merged.add(TextRun("", runs.firstOrNull()?.props ?: markProps))
        }
        return copy(runs = merged)
    }

    fun slice(start: Int, end: Int): List<TextRun> {
        val s = start.coerceIn(0, length)
        val e = end.coerceIn(s, length)
        if (s == e) return emptyList()
        val out = mutableListOf<TextRun>()
        var pos = 0
        for (run in runs) {
            val runStart = pos
            val runEnd = pos + run.text.length
            pos = runEnd
            if (runEnd <= s || runStart >= e) continue
            val localStart = (s - runStart).coerceAtLeast(0)
            val localEnd = (e - runStart).coerceAtMost(run.text.length)
            if (localEnd > localStart) {
                out.add(run.copy(text = run.text.substring(localStart, localEnd)))
            }
        }
        return out
    }

    fun withReplacedText(newText: String): Paragraph {
        if (newText == plainText()) return this
        if (runs.size <= 1) {
            val props = runs.firstOrNull()?.props ?: markProps
            return copy(runs = listOf(TextRun(newText, props, runs.firstOrNull()?.hyperlinkUrl)))
        }
        // Preserve per-character formatting across common prefix/suffix when editing via IME
        val oldText = plainText()
        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
        var suffix = 0
        while (suffix < (minLen - prefix) &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }
        val inserted = newText.substring(prefix, newText.length - suffix)
        val insertProps = if (prefix > 0) charPropsAt(prefix) else charPropsAt(0)
        val resultRuns = mutableListOf<TextRun>()
        resultRuns.addAll(slice(0, prefix))
        if (inserted.isNotEmpty()) {
            resultRuns.add(TextRun(inserted, insertProps))
        }
        resultRuns.addAll(slice(oldText.length - suffix, oldText.length))
        return copy(runs = resultRuns).normalized()
    }

    companion object {
        fun of(text: String, props: CharProps = CharProps.EMPTY, paraProps: ParaProps = ParaProps.EMPTY): Paragraph =
            Paragraph(runs = listOf(TextRun(text, props)), props = paraProps, markProps = props)
    }
}
