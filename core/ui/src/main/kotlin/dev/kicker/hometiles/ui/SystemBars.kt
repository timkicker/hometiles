package dev.kicker.hometiles.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * hides the status and navigation bars. `PLAN.md` 4.2.
 *
 * on this device that is about forty of 605 dp, seven percent, which is one more tile row
 * (measured 02.09.2026).
 */
object SystemBars {

    /** no hard hiding: locking the pull-down would lock away the notifications for good. */
    enum class Behaviour { VISIBLE, HIDDEN_SWIPE_SHOWS, STATUS_HIDDEN_SWIPE_SHOWS }

    fun behaviourFor(fullScreen: Boolean, keepNavigation: Boolean = false): Behaviour = when {
        !fullScreen -> Behaviour.VISIBLE
        keepNavigation -> Behaviour.STATUS_HIDDEN_SWIPE_SHOWS
        else -> Behaviour.HIDDEN_SWIPE_SHOWS
    }
}

/** applies [SystemBars.behaviourFor] to the window. */
@Composable
fun SystemBarsEffect(fullScreen: Boolean, keepNavigation: Boolean = false) {
    val view = LocalView.current
    LaunchedEffect(fullScreen, keepNavigation, view) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        when (SystemBars.behaviourFor(fullScreen, keepNavigation)) {
            SystemBars.Behaviour.VISIBLE -> {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }

            SystemBars.Behaviour.HIDDEN_SWIPE_SHOWS -> {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }

            SystemBars.Behaviour.STATUS_HIDDEN_SWIPE_SHOWS -> {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.show(WindowInsetsCompat.Type.navigationBars())
                controller.hide(WindowInsetsCompat.Type.statusBars())
            }
        }
    }
}
