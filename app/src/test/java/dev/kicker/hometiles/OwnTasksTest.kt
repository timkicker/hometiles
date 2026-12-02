package dev.kicker.hometiles

import dev.kicker.hometiles.settings.SettingsLeave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * phone, messages, contacts and settings stand in recent apps (user mail 02.12.2026). in the
 * home screen's task, which is excluded from recents, they never did.
 */
class OwnTasksTest {

    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val main = Quelltext.withoutComments("dev/kicker/hometiles/MainActivity.kt")

    private fun block(name: String): String {
        val start = manifest.indexOf("android:name=\"$name\"")
        assertTrue("$name not in the manifest", start >= 0)
        return manifest.substring(start, manifest.indexOf(">", start))
    }

    private val own = mapOf(
        ".phone.DialerActivity" to "phone",
        ".sms.SmsActivity" to "messages",
        ".contacts.ContactsActivity" to "contacts",
        ".settings.SettingsActivity" to "settings",
    )

    @Test
    fun `each has a task and a name of its own`() {
        val affinities = own.map { (name, label) ->
            val tag = block(name)
            assertTrue("$name has no label for its recents card", "android:label=\"@string/$label\"" in tag)
            Regex("""android:taskAffinity="([^"]+)"""").find(tag)?.groupValues?.get(1)
                ?: error("$name has no task of its own")
        }
        assertEquals("two screens share a task", affinities.size, affinities.toSet().size)
        assertTrue(affinities.none { it.isBlank() })
    }

    @Test
    fun `the tiles open them in that task`() {
        val tiles = listOf("DIALER", "MISSED_CALLS", "MESSAGES", "CONTACTS", "SETTINGS", "FAVOURITES", "CALL_LOG")
        tiles.forEach { tile ->
            val start = Regex("""Builtin\.$tile -> startActivity\((.*?)\)\s*\n\s*(Builtin|//)""", RegexOption.DOT_MATCHES_ALL)
                .find(main)?.groupValues?.get(1) ?: error("tile $tile not found")
            assertTrue("tile $tile opens in the home screen's task", ".ownTask()" in start)
        }
        assertTrue(Regex("""onSettings = \{ startActivity\(Intent\(this, SettingsActivity::class\.java\)\.ownTask\(\)\) \}""").containsMatchIn(main))
        val helper = Quelltext.cut(main, "private fun Intent.ownTask()")
        assertTrue("FLAG_ACTIVITY_NEW_TASK" in helper)
    }

    @Test
    fun `settings with a pin close when their task goes back`() {
        assertTrue(SettingsLeave.taskLeft("a.Settings", "a.Settings"))
        assertTrue(SettingsLeave.taskLeft(null, "a.Settings"))
        assertFalse(SettingsLeave.taskLeft("com.android.documentsui.picker.PickActivity", "a.Settings"))
        val stop = Quelltext.cut(
            Quelltext.withoutComments("dev/kicker/hometiles/settings/SettingsActivity.kt"),
            "override fun onStop()", "private fun topOfTask()",
        )
        assertTrue("Pin.usable(" in stop && "finish()" in stop)
    }
}
