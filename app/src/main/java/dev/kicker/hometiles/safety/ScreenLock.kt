package dev.kicker.hometiles.safety

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Build
import dev.kicker.hometiles.R
import dev.kicker.hometiles.actions.Intents
import dev.kicker.hometiles.ui.Notice

/** what the lock tile does (issue #38). */
object ScreenLock {

    /**
     * android 9 is the first to lock from a service. below it the tile says so instead of
     * doing nothing; without the service it says what to switch on and leads there.
     */
    fun lock(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            Notice.show(context, R.string.lock_screen_needs_android_9)
            return
        }
        val service = ScreenLockAccess.running
        if (service == null) {
            Notice.show(context, R.string.lock_screen_switch_on)
            Intents.accessibilitySettings(context)
            return
        }
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    }
}
