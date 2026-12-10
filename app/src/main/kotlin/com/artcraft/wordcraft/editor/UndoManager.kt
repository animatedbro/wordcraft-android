package com.artcraft.wordcraft.editor

import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.Document

data class UndoSnapshot(
    val document: Document,
    val selection: DocSelection,
    val timestampMs: Long,
    val isTyping: Boolean
)

class UndoManager(private val maxSteps: Int = 100) {
    private val undoStack = ArrayDeque<UndoSnapshot>()
    private val redoStack = ArrayDeque<UndoSnapshot>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun record(
        previousDoc: Document,
        previousSelection: DocSelection,
        isTyping: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        redoStack.clear()
        val top = undoStack.lastOrNull()
        // Coalesce consecutive typing within 1200ms into a single undo step
        if (isTyping && top != null && top.isTyping && (nowMs - top.timestampMs) < 1200L) {
            return
        }
        undoStack.addLast(
            UndoSnapshot(
                document = previousDoc,
                selection = previousSelection,
                timestampMs = nowMs,
                isTyping = isTyping
            )
        )
        while (undoStack.size > maxSteps) {
            undoStack.removeFirst()
        }
    }

    fun undo(currentDoc: Document, currentSelection: DocSelection): UndoSnapshot? {
        val snap = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(
            UndoSnapshot(
                document = currentDoc,
                selection = currentSelection,
                timestampMs = System.currentTimeMillis(),
                isTyping = false
            )
        )
        return snap
    }

    fun redo(currentDoc: Document, currentSelection: DocSelection): UndoSnapshot? {
        val snap = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(
            UndoSnapshot(
                document = currentDoc,
                selection = currentSelection,
                timestampMs = System.currentTimeMillis(),
                isTyping = false
            )
        )
        return snap
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
