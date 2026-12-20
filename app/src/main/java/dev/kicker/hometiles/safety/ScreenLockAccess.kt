package dev.kicker.hometiles.safety

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * locks the screen when the lock tile asks, and does nothing else (issue #38). it sees no
 * events and no window content, see `screen_lock_access.xml`.
 *
 * an accessibility service and not a device admin: `lockNow` of a device admin makes the
 * next unlock take the pin even where a fingerprint was set up, and an admin app cannot be
 * uninstalled before it is switched off again.
 */
class ScreenLockAccess : AccessibilityService() {
    override fun onServiceConnected() {
        running = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        running = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        /** the connected service, null while it is switched off. */
        @Volatile
        var running: ScreenLockAccess? = null
            private set
    }
}
