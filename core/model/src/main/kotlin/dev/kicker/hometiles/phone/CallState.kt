package dev.kicker.hometiles.phone

import dev.kicker.hometiles.data.AudioRoute

enum class CallStatus { RINGING, DIALING, CONNECTING, ACTIVE, HOLDING, DISCONNECTING, DISCONNECTED, OTHER }

enum class CallAction {
    ANSWER,
    REJECT,
    HANG_UP,
    HOLD,
    UNHOLD,
    MUTE,
    UNMUTE,
    SPEAKER,

    /** without this, "speaker" only ever switched on and stayed on until hanging up. */
    SPEAKER_OFF,

    /**
     * takes the place of [SPEAKER] **once a bluetooth device is there**: with three routes a
     * toggle no longer works, and a fourth button row does not fit on three inches. without
     * bluetooth the toggle stays, because an extra step for the common case is a bad trade.
     */
    AUDIO,

    /**
     * takes the place of [HOLD]: while someone waits on the line, "hold" is the wrong
     * question. without it the held call was unreachable and no button led back.
     */
    SWITCH,

    /**
     * both calls into one conference (user mail 25.11.2026: only switching was there). it
     * takes the place of [KEYPAD] while two calls wait: a sixth row does not fit the small
     * phone, and once merged the conference is one call and the keypad is back.
     */
    MERGE,

    /**
     * the people in a merged call, each with a way to end only their part (user mail
     * 02.12.2026). it takes the place of [KEYPAD] the same way [MERGE] does.
     */
    MEMBERS,
    KEYPAD,

    /** turn the call down and say why in a short message. */
    REJECT_WITH_TEXT,

    /**
     * a second call rings while one runs: answer it and keep the first one waiting. this is
     * what [ANSWER] does there anyway; the label says so, because "answer" alone left open
     * what happens to the first caller (issue #37).
     */
    HOLD_AND_ANSWER,

    /** a second call rings while one runs: end the first one, then answer (issue #37). */
    END_AND_ANSWER,
}

data class CallView(
    val status: CallStatus,
    val number: String,
    val name: String?,
    val photoUri: String? = null,
    val startedAtMillis: Long?,
    val muted: Boolean = false,
    val audioRoute: AudioRoute = AudioRoute.EARPIECE,
    /** with bluetooth the toggle becomes a choice. */
    val bluetoothAvailable: Boolean = false,
    /**
     * name or number of the second call.
     *
     * this used to be a boolean that was set and never read, so a second call passed the
     * surface without trace: the screen showed only the new caller, and that someone else
     * was still on the line stood nowhere.
     */
    val otherName: String? = null,
    val otherHeld: Boolean = false,
    /** a second call is there at all, even one without name or number. */
    val hasOther: Boolean = false,
    /**
     * the running call can be put on hold. one that cannot is ended by telecom when the new
     * one is answered, so "hold and answer" would say the opposite of what happens.
     */
    val otherCanHold: Boolean = true,
    /** telecom says the two calls can become one; only the network knows, so it is asked. */
    val canMerge: Boolean = false,
    /** who is in the conference, in telecom's order; empty without one. */
    val members: List<String> = emptyList(),
)

/**
 * which of several calls is in front.
 *
 * the order is the order of the decision that is due: ringing (answer or not?) before the
 * running call before the held one. showing the most recently changed one meant sometimes
 * the one and sometimes the other.
 */
object CallForeground {

    /**
     * [children] marks the members of a conference, one flag per call. telecom reports a
     * conference as the conference itself **plus** every member, each as a call of its own;
     * a member on the screen would be the same conversation shown twice. an empty list means
     * no conference is running, which is the ordinary case.
     */
    fun pick(states: List<CallStatus>, children: List<Boolean> = emptyList()): Int? {
        val shown = states.indices.filterNot { children.getOrElse(it) { false } }
        if (shown.isEmpty()) return null
        return shown.firstOrNull { states[it] == CallStatus.RINGING }
            ?: shown.firstOrNull { states[it] == CallStatus.ACTIVE }
            ?: shown.first()
    }

    /**
     * the other call beside the one in front, or null while there is only one.
     *
     * conference members are skipped here too: naming one of them as the second call told
     * the user somebody else was waiting, when it was the same conversation.
     */
    fun other(children: List<Boolean>, front: Int): Int? =
        children.indices.firstOrNull { it != front && !children[it] }
}

/**
 * which buttons appear in which state.
 *
 * this is where a mistake really hurts: a "hang up" on a ringing call looks like "reject",
 * and a missing "answer" makes the phone useless. hence one table here instead of scattered
 * conditions in the surface.
 */
object CallActions {

    /**
     * whether the home screen offers the way back to the call. the quiet notice alone was not
     * enough: on the home screen nothing showed that a call still ran (Tim, 14.12.2026).
     * ringing has its own full screen notice, an ending call is gone a moment later.
     */
    fun offersWayBack(status: CallStatus): Boolean = when (status) {
        CallStatus.ACTIVE, CallStatus.HOLDING, CallStatus.DIALING, CallStatus.CONNECTING -> true
        CallStatus.RINGING, CallStatus.DISCONNECTING, CallStatus.DISCONNECTED, CallStatus.OTHER -> false
    }

    fun availableFor(view: CallView): List<CallAction> = when (view.status) {
        // a withheld number cannot be written to, and a button that promises a message and
        // then sends none is worse than no button. see `PhoneNumbers.isDialable`.
        // a second call while one runs: hold or end the first one, the choice phones offer
        // there (issue #37). end and answer sits second, under the safer one, and is not red.
        CallStatus.RINGING -> if (view.hasOther) listOfNotNull(
            CallAction.HOLD_AND_ANSWER.takeIf { view.otherCanHold },
            CallAction.END_AND_ANSWER,
            CallAction.REJECT,
            CallAction.REJECT_WITH_TEXT.takeIf { PhoneNumbers.isDialable(view.number) },
        ) else listOfNotNull(
            CallAction.ANSWER,
            CallAction.REJECT,
            CallAction.REJECT_WITH_TEXT.takeIf { PhoneNumbers.isDialable(view.number) },
        )

        CallStatus.DIALING, CallStatus.CONNECTING -> listOf(
            CallAction.HANG_UP,
            audioRow(view),
            if (view.muted) CallAction.UNMUTE else CallAction.MUTE,
        )

        CallStatus.ACTIVE -> listOf(
            CallAction.HANG_UP,
            if (view.muted) CallAction.UNMUTE else CallAction.MUTE,
            audioRow(view),
            if (view.otherHeld) CallAction.SWITCH else CallAction.HOLD,
            when {
                view.otherHeld && view.canMerge -> CallAction.MERGE
                view.members.size >= 2 -> CallAction.MEMBERS
                else -> CallAction.KEYPAD
            },
        )

        CallStatus.HOLDING -> listOf(CallAction.HANG_UP, CallAction.UNHOLD)

        CallStatus.DISCONNECTING, CallStatus.DISCONNECTED, CallStatus.OTHER -> emptyList()
    }

    /**
     * the actions as rows on the screen. mute and the sound route share one row, mute on the
     * left; hold shares its row with record when [recordOffered] (see
     * `CallRecording.SHARES_ROW_WITH`). full rows come first in their order, the halved ones
     * after them as one block: one split row between full ones looked lopsided, and so did a
     * full keypad under the halves (tim, 14.12.2026).
     */
    fun inRows(actions: List<CallAction>, recordOffered: Boolean = false): List<List<CallAction>> {
        val mute = actions.firstOrNull { it in MUTE_ROW }
        val sound = actions.firstOrNull { it in SOUND_ROW }
        val rows = actions.mapNotNull { action ->
            when {
                mute == null || sound == null -> listOf(action)
                action == mute -> listOf(mute, sound)
                action == sound -> null
                else -> listOf(action)
            }
        }
        val halved = rows.filter { it.size > 1 || (recordOffered && it.single() in CallRecording.SHARES_ROW_WITH) }
        return (rows - halved.toSet()) + halved
    }

    /** only a running call takes digits; a ringing one needs its own rows. */
    fun keypadFits(view: CallView): Boolean = view.status == CallStatus.ACTIVE

    private val MUTE_ROW = setOf(CallAction.MUTE, CallAction.UNMUTE)
    private val SOUND_ROW = setOf(CallAction.SPEAKER, CallAction.SPEAKER_OFF, CallAction.AUDIO)

    /**
     * with all five rows the keypad was left a strip of five dp, so entering a number during
     * a call ("press 1 for english") was impossible. two rows stay: hang up, because it
     * matters most, and the keypad itself, so the way back stays visible.
     */
    fun whileKeypad(view: CallView): List<CallAction> =
        if (!keypadFits(view)) {
            availableFor(view)
        } else {
            availableFor(view).filter { it == CallAction.HANG_UP || it == CallAction.KEYPAD }
        }

    private fun audioRow(view: CallView): CallAction = when {
        view.bluetoothAvailable -> CallAction.AUDIO
        view.audioRoute == AudioRoute.SPEAKER -> CallAction.SPEAKER_OFF
        else -> CallAction.SPEAKER
    }

    /** null until connected. */
    fun durationSeconds(view: CallView, nowMillis: Long): Long? {
        val started = view.startedAtMillis ?: return null
        if (view.status != CallStatus.ACTIVE && view.status != CallStatus.HOLDING) return null
        return ((nowMillis - started) / 1000L).coerceAtLeast(0L)
    }

    /** mm:ss, and h:mm:ss from an hour on. */
    fun formatDuration(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        val hours = s / 3600
        val minutes = (s % 3600) / 60
        val secs = s % 60
        return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs)
        else "%d:%02d".format(minutes, secs)
    }

    /**
     * name, else number, else [unknown].
     *
     * a hard-coded "?" used to fill half the screen for a withheld number, which is one of
     * the commonest cases: that looks like a fault of the app, not like information about
     * the caller.
     */
    fun headline(view: CallView, unknown: String): String =
        view.name?.takeIf { it.isNotBlank() }
            ?: PhoneNumbers.forDisplay(view.number).takeIf { it.isNotBlank() }
            ?: unknown
}

/**
 * what stands over a conference. it has no number of its own, so without this the screen
 * said "unknown" while two people were on the line (emulator, 25.11.2026).
 */
object ConferenceName {

    /** null without members, so the ordinary fallback still applies. */
    fun of(members: List<String>): String? =
        members.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.joinToString(", ")
}
