package dev.kicker.hometiles.tiles

import dev.kicker.hometiles.data.Cell
import dev.kicker.hometiles.data.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** issue #27: an upright grid turns with the phone and nothing else does. */
class GridTurnTest {

    private val upright = Screen(
        id = "s",
        name = "s",
        cols = 2,
        rows = 3,
        cells = listOf(Cell(x = 0, y = 0), Cell(x = 1, y = 0, h = 2), Cell(x = 0, y = 2, w = 2)),
    )

    @Test
    fun `an upright grid turns on a lying screen`() {
        assertTrue(GridTurn.turns(2, 3, width = 854f, height = 480f))
    }

    @Test
    fun `nothing turns on an upright screen`() {
        assertFalse(GridTurn.turns(2, 3, width = 480f, height = 854f))
        assertFalse("a wide grid was chosen wide.", GridTurn.turns(3, 2, width = 480f, height = 854f))
    }

    @Test
    fun `a grid laid out lying stays as it is`() {
        assertFalse(GridTurn.turns(3, 2, width = 854f, height = 480f))
        assertFalse(GridTurn.turns(3, 3, width = 854f, height = 480f))
    }

    @Test
    fun `row one column three becomes column one row three`() {
        val turned = GridTurn.screen(upright)
        assertEquals(3, turned.cols)
        assertEquals(2, turned.rows)
        assertEquals(Cell(x = 2, y = 0, w = 1, h = 2), turned.cells[2])
        assertEquals(Cell(x = 0, y = 1, w = 2, h = 1), turned.cells[1])
        // every slot still holds what it held.
        for (x in 0 until upright.cols) for (y in 0 until upright.rows) {
            assertEquals(upright.cellAt(x, y)?.button, turned.cellAt(y, x)?.button)
        }
    }

    @Test
    fun `turned twice is the cell in the file`() {
        upright.cells.forEach { assertEquals(it, GridTurn.cell(GridTurn.cell(it))) }
    }
}
