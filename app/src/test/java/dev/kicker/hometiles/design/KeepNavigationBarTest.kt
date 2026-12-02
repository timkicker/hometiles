package dev.kicker.hometiles.design

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertTrue
import org.junit.Test

/** issue #30: full screen may keep the bottom bar, for a navigation bar of another app. */
class KeepNavigationBarTest {

    @Test
    fun `the home screen passes the setting on`() {
        val main = Quelltext.withoutComments("dev/kicker/hometiles/MainActivity.kt")
        assertTrue("SystemBarsEffect(config.appearance.fullScreen, config.appearance.keepNavigationBar)" in main)
    }

    @Test
    fun `kept means the bottom bar shows and only the top one goes`() {
        val bars = Quelltext.withoutComments("dev/kicker/hometiles/ui/SystemBars.kt")
        val kept = Quelltext.cut(bars, "SystemBars.Behaviour.STATUS_HIDDEN_SWIPE_SHOWS ->", "\n        }\n")
        assertTrue("show(WindowInsetsCompat.Type.navigationBars())" in kept)
        assertTrue("hide(WindowInsetsCompat.Type.statusBars())" in kept)
        assertTrue("systemBars()" !in kept)
    }
}
