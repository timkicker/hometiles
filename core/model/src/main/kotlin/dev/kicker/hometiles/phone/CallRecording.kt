package dev.kicker.hometiles.phone

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * when a call is recorded and what the file is called.
 *
 * the recording itself needs an accessibility service of our own: from android 10 an app
 * that records during a call gets silence, being the phone app changes nothing, and only a
 * uid with an enabled accessibility service may capture with `VOICE_RECOGNITION`
 * (AudioPolicyService::updateUidStates_l, android 11). the same way as axet's call
 * recorder on f-droid. tim asked for it on 14.12.2026.
 */
object CallRecording {

    /** enough for speech, about 14 MB an hour. */
    const val SAMPLE_RATE = 16_000
    const val BIT_RATE = 32_000

    /** the folder under Music, where any player and file app finds the recordings. */
    const val FOLDER = "HomeTiles"

    /** the row record shares, halved: hold, or what stands in its place. */
    val SHARES_ROW_WITH = setOf(CallAction.HOLD, CallAction.UNHOLD, CallAction.SWITCH)

    /** a held call keeps record, or a running recording could not be stopped. */
    fun offeredFor(status: CallStatus): Boolean =
        status == CallStatus.ACTIVE || status == CallStatus.HOLDING

    /** "record every call" starts once the call is taken, never while it rings. */
    fun startsByItself(always: Boolean, status: CallStatus): Boolean =
        always && status == CallStatus.ACTIVE

    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss")

    /** "2026-12-14 15-03-20 Anna Berger.m4a": sorted by time, readable by name. */
    fun fileName(start: LocalDateTime, who: String): String {
        val clean = who
            .map { if (it.isISOControl() || it in FORBIDDEN) ' ' else it }
            .joinToString("")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_NAME)
            .trim()
        val name = if (clean.isEmpty()) stamp.format(start) else "${stamp.format(start)} $clean"
        return "$name.m4a"
    }

    /** what fat and most file systems refuse in a file name. */
    private const val FORBIDDEN = "/\\:*?\"<>|"
    private const val MAX_NAME = 60
}
