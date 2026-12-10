package com.artcraft.wordcraft.model

import androidx.compose.runtime.Immutable

@JvmInline
value class DocId(val value: String)

@Immutable
data class DocPosition(
    val blockIndex: Int = 0,
    val offset: Int = 0
) : Comparable<DocPosition> {
    override fun compareTo(other: DocPosition): Int {
        val b = blockIndex.compareTo(other.blockIndex)
        return if (b != 0) b else offset.compareTo(other.offset)
    }
}

@Immutable
data class DocSelection(
    val anchor: DocPosition = DocPosition(),
    val focus: DocPosition = DocPosition()
) {
    val isCollapsed: Boolean get() = anchor == focus
    val start: DocPosition get() = if (anchor <= focus) anchor else focus
    val end: DocPosition get() = if (anchor <= focus) focus else anchor
}
