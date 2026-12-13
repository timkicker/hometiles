package dev.kicker.hometiles.tiles

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertTrue
import org.junit.Test

/** a tile with a few lines of text that does nothing when tapped (issue #33). */
class NoteTileTest {

    private val main = Quelltext.withoutComments("dev/kicker/hometiles/MainActivity.kt")
    private val editor = Quelltext.withoutComments("dev/kicker/hometiles/tiles/TileEditorActivity.kt")
    private val view = Quelltext.withoutComments("dev/kicker/hometiles/ui/HomeScreenView.kt")

    @Test
    fun `a tap does nothing`() {
        assertTrue("is ButtonAction.Note -> Unit" in main)
    }

    @Test
    fun `the editor offers it and writes it`() {
        val row = Quelltext.cut(editor, "R.string.editor_pick_note),", "onClick = onPickNote")
        assertTrue(row.isNotEmpty())
        val done = Quelltext.cut(editor, "Mode.EDIT_NOTE -> NoteEditor(", "Mode.PICK_LONG_PRESS ->")
        assertTrue("assignAction(ButtonAction.Note(text))" in done)
    }

    @Test
    fun `the tile shows the text itself`() {
        val tile = Quelltext.cut(view, "is ButtonAction.Note -> BigTile(", "ButtonAction.None -> EmptyTile(")
        assertTrue("NoteContent(action.text)" in tile)
    }
}
