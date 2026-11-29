package dev.kicker.hometiles.tiles

import dev.kicker.hometiles.data.Cell
import dev.kicker.hometiles.data.Screen

/**
 * a grid laid out upright turns with the phone: rows become columns, so the tiles keep
 * their shape instead of turning into flat strips (issue #27).
 *
 * only that way round. a grid wider than tall was chosen so on purpose, and turning it on an
 * upright phone would undo somebody's layout. the saved screen never changes, only what is
 * drawn; whoever edits a tile edits the one in the file.
 */
object GridTurn {

    fun turns(cols: Int, rows: Int, width: Float, height: Float): Boolean =
        width > height && rows > cols

    fun screen(screen: Screen): Screen = screen.copy(
        cols = screen.rows,
        rows = screen.cols,
        cells = screen.cells.map(::cell),
    )

    /** its own inverse: turned twice is the cell in the file again. */
    fun cell(cell: Cell): Cell = cell.copy(x = cell.y, y = cell.x, w = cell.h, h = cell.w)
}
