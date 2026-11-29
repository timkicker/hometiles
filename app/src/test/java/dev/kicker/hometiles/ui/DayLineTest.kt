package dev.kicker.hometiles.ui

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** the day clock line is drawn where the clock is, and said in every language (issue #28). */
class DayLineTest {

    @Test
    fun `tile and header draw the line`() {
        val tile = Quelltext.withoutComments("dev/kicker/hometiles/ui/InfoTiles.kt")
        val header = Quelltext.withoutComments("dev/kicker/hometiles/ui/HomeHeader.kt")
        assertTrue("tile", Regex("""if \(ClockFormat\.showsDayPart\(clock\)\) \{\s*Text\(\s*text = dayLine\(now, locale\)""").containsMatchIn(tile))
        assertTrue("header", "if (ClockFormat.showsDayPart(clock)) \"\${dayLine(now, locale)}, \$date\" else date" in header)
    }

    @Test
    fun `every part of the day keeps the weekday`() {
        File("src/main/res").listFiles { f -> f.name.startsWith("values") }!!.forEach { dir ->
            val strings = File(dir, "strings.xml").takeIf { it.exists() }?.readText() ?: return@forEach
            listOf("morning", "afternoon", "evening", "night").forEach { part ->
                val value = Regex("""<string name="day_part_$part">([^<]*)</string>""").find(strings)?.groupValues?.get(1)
                assertTrue("${dir.name}: day_part_$part missing", value != null)
                assertTrue("${dir.name}: day_part_$part drops the weekday", "%1\$s" in value!!)
            }
        }
    }
}
