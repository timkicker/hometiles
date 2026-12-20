package dev.kicker.hometiles.safety

import dev.kicker.hometiles.Quelltext
import dev.kicker.hometiles.data.Builtin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** the lock tile (issue #38). */
class ScreenLockTest {

    @Test
    fun `the lock service sees nothing`() {
        val xml = File("src/main/res/xml/screen_lock_access.xml").readText()
        assertTrue("android:canRetrieveWindowContent=\"false\"" in xml)
        assertFalse("the lock service listens to events.", "accessibilityEventTypes" in xml)
    }

    @Test
    fun `locking is the one thing it does`() {
        val lock = Quelltext.withoutComments("dev/kicker/hometiles/safety/ScreenLock.kt")
        val actions = Regex("GLOBAL_ACTION_[A-Z_]+").findAll(lock).map { it.value }.toSet()
        assertEquals(setOf("GLOBAL_ACTION_LOCK_SCREEN"), actions)
        val service = Quelltext.withoutComments("dev/kicker/hometiles/safety/ScreenLockAccess.kt")
        assertFalse("the service acts on its own.", "performGlobalAction" in service)
    }

    @Test
    fun `it is a service of its own, apart from call recording`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(".safety.ScreenLockAccess" in manifest)
        assertTrue("@xml/screen_lock_access" in manifest)
    }

    @Test
    fun `a stored tile keeps its meaning`() {
        assertEquals(Builtin.LOCK_SCREEN, Builtin.entries.last())
    }

    @Test
    fun `the tile says what is missing instead of doing nothing`() {
        val lock = Quelltext.withoutComments("dev/kicker/hometiles/safety/ScreenLock.kt")
        assertTrue("R.string.lock_screen_needs_android_9" in lock)
        assertTrue("R.string.lock_screen_switch_on" in lock && "Intents.accessibilitySettings" in lock)
    }
}
