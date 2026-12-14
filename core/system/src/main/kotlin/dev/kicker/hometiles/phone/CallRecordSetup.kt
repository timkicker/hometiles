package dev.kicker.hometiles.phone

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager

/**
 * is the accessibility part of call recording switched on? here and not beside the service,
 * so the settings ask without reaching into the phone screens. see `CallRecordAccess`.
 */
object CallRecordSetup {

    /** the service's class; CallRecordingRulesTest holds it to the real one. */
    const val SERVICE = "dev.kicker.hometiles.phone.CallRecordAccess"

    fun enabled(context: Context): Boolean {
        val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
        return manager
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any {
                val info = it.resolveInfo?.serviceInfo
                info?.packageName == context.packageName && info?.name == SERVICE
            }
    }
}
