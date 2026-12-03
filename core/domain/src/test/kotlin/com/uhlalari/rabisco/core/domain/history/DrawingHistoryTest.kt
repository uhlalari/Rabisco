package com.uhlalari.rabisco.core.domain.history

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.model.StylusSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingHistoryTest {

    private fun stroke() = Stroke(listOf(StylusSample(Vec2.Zero)), BrushKind.PENCIL, InkColor.Black, BrushSize.Default)

    @Test
    fun `starts empty`() {
        val history = DrawingHistory()
        assertTrue(history.strokes.isEmpty())
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
    }

    @Test
    fun `undo and redo a multi stroke edit`() {
        val a = stroke()
        val mirrored = listOf(stroke(), stroke())
        val history = DrawingHistory().add(listOf(a)).add(mirrored)

        val undone = history.undo()
        assertEquals(listOf(a), undone.strokes)
        assertTrue(undone.canRedo)

        val redone = undone.redo()
        assertEquals(listOf(a) + mirrored, redone.strokes)
        assertFalse(redone.canRedo)
    }

    @Test
    fun `clear is undoable`() {
        val a = stroke()
        val cleared = DrawingHistory().add(listOf(a)).clear()
        assertTrue(cleared.strokes.isEmpty())
        assertEquals(listOf(a), cleared.undo().strokes)
        assertTrue(cleared.undo().redo().strokes.isEmpty())
    }

    @Test
    fun `new edit drops redo stack`() {
        val history = DrawingHistory().add(listOf(stroke())).undo().add(listOf(stroke()))
        assertFalse(history.canRedo)
    }

    @Test
    fun `no-op operations return same instance`() {
        val empty = DrawingHistory()
        assertSame(empty, empty.undo())
        assertSame(empty, empty.redo())
        assertSame(empty, empty.clear())
        assertSame(empty, empty.add(emptyList()))
    }

    @Test
    fun `limit keeps drawing but caps undo`() {
        var history = DrawingHistory(limit = 2)
        repeat(5) { history = history.add(listOf(stroke())) }
        assertEquals(5, history.strokes.size)
        history = history.undo().undo()
        assertEquals(3, history.strokes.size)
        assertFalse(history.canUndo)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `limit must be positive`() {
        DrawingHistory(limit = 0)
    }

    @Test
    fun `replace swaps strokes in place and undoes in one step`() {
        val a = stroke()
        val dust = stroke()
        val c = stroke()
        val moved = stroke()
        val history = DrawingHistory().add(listOf(a, dust, c)).replace(listOf(dust), listOf(moved))
        assertEquals(listOf(a, moved, c), history.strokes)
        assertEquals(listOf(a, dust, c), history.undo().strokes)
        assertSame(history, history.replace(listOf(stroke()), emptyList()))
    }
}
