package com.artcraft.wordcraft.editor

import com.artcraft.wordcraft.model.Block
import com.artcraft.wordcraft.model.DocPosition
import com.artcraft.wordcraft.model.DocSelection
import com.artcraft.wordcraft.model.Document
import com.artcraft.wordcraft.model.Numbering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorStateUndoTest {

    @Test
    fun splitMergeAndListContinuationWithUndoRedo() {
        val state = EditorState(Document.fromPlainText("Hello World"))
        val sel = DocSelection(DocPosition(0, 0), DocPosition(0, 5))
        assertTrue(state.execute(EditorCommand.ToggleBold(sel)))
        assertEquals(true, (state.document.body[0] as Block.ParagraphBlock).paragraph.runs[0].props.bold)

        assertTrue(state.execute(EditorCommand.SplitParagraphAt(0, 5)))
        assertEquals(2, state.document.body.size)
        assertEquals("Hello", (state.document.body[0] as Block.ParagraphBlock).paragraph.plainText())
        assertEquals(" World", (state.document.body[1] as Block.ParagraphBlock).paragraph.plainText())

        assertTrue(state.undo())
        assertEquals(1, state.document.body.size)
        assertEquals("Hello World", (state.document.body[0] as Block.ParagraphBlock).paragraph.plainText())

        assertTrue(state.redo())
        assertEquals(2, state.document.body.size)
    }

    @Test
    fun enterOnEmptyListItemExitsList() {
        val state = EditorState(Document.fromPlainText("Item 1"))
        state.execute(EditorCommand.ToggleBulletList(0))
        state.execute(EditorCommand.SplitParagraphAt(0, 6))
        assertEquals(2, state.document.body.size)
        assertEquals(
            Numbering.BULLET_NUM_ID,
            (state.document.body[1] as Block.ParagraphBlock).paragraph.props.numbering?.numId
        )

        // Pressing Enter on empty second list item exits list
        state.execute(EditorCommand.SplitParagraphAt(1, 0))
        assertEquals(2, state.document.body.size)
        assertNull((state.document.body[1] as Block.ParagraphBlock).paragraph.props.numbering)
    }
}
