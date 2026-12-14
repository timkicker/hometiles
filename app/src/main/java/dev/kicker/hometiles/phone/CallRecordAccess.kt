package dev.kicker.hometiles.phone

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * does nothing, and that is all it is for: while it is switched on, android lets this app
 * hear the call. without it a recording during a call is silence. see [CallRecording], and
 * [CallRecordSetup] for whether it is on.
 *
 * no event types and no window content in `call_record_access.xml`: it sees nothing and
 * presses nothing.
 */
class CallRecordAccess : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
