package dev.kicker.hometiles.ui

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * the home screen draws a turned grid but hands out the cell in the file (issue #27).
 * without turning back, a long press on the third tile of a lying phone would open the
 * editor on another one.
 */
class TurnedGridTest {

    private val view = Quelltext.withoutComments("dev/kicker/hometiles/ui/HomeScreenView.kt")

    @Test
    fun `the drawn grid is the turned one`() {
        assertTrue(Regex("""val screen = if \(turned\) GridTurn\.screen\(screen\) else screen""").containsMatchIn(view))
    }

    @Test
    fun `what goes out is turned back`() {
        assertTrue("activate", "onActivate(if (turned) GridTurn.cell(it) else it)" in view)
        assertTrue("long press", "if (turned) onEdit(y, x) else onEdit(x, y)" in view)
        assertTrue("menu key", "if (turned) onMenu(y, x) else onMenu(x, y)" in view)
    }
}
