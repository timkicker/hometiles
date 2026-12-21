package dev.kicker.hometiles.phone

import android.telecom.Call
import android.telecom.InCallService
import dev.kicker.hometiles.data.AudioRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * the running call, between service and screen.
 *
 * the [Call] reference stays in the service process; the screen only calls the verbs.
 */
object InCallRepository {

    private val _call = MutableStateFlow<CallView?>(null)
    val call: StateFlow<CallView?> = _call.asStateFlow()

    private var current: Call? = null

    /** the second call, if there is one, for [switchCall]. */
    private var other: Call? = null

    /** the members of a conference, in the order of [CallView.members]. */
    private var members: List<Call> = emptyList()

    // `InCallService`, not `BigInCallService`: only `setMuted` and `setAudioRoute` are
    // needed, and both come from the system. the own class would tie this to the app module.
    private var service: InCallService? = null

    fun attach(inCallService: InCallService) {
        service = inCallService
    }

    fun detach() {
        service = null
        current = null
        other = null
        members = emptyList()
        _call.value = null
    }

    fun publish(call: Call?, view: CallView?, other: Call? = null, members: List<Call> = emptyList()) {
        current = call
        this.other = other
        this.members = members
        _call.value = view
    }

    fun answer() = runCatching { current?.answer(0) }
    fun reject() = runCatching { current?.reject(false, null) }

    /**
     * end the call that runs, then answer the one that rings (issue #37). the answer waits
     * for the first call to be gone: answered at once, telecom would put the first one on
     * hold instead of ending it.
     */
    fun endAndAnswer() = runCatching {
        val ringing = current ?: return@runCatching
        // a second tap while the first call is still ending would answer twice.
        if (answerAfterEnd === ringing) return@runCatching
        val running = other
        if (running == null || running.state == Call.STATE_DISCONNECTED) {
            ringing.answer(0)
            return@runCatching
        }
        running.registerCallback(object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                if (state != Call.STATE_DISCONNECTED) return
                call.unregisterCallback(this)
                answerAfterEnd = null
                ringing.answer(0)
            }
        })
        answerAfterEnd = ringing
        running.disconnect()
    }

    @Volatile
    private var answerAfterEnd: Call? = null

    /**
     * turn the call down and hand a short text to telecom.
     *
     * **telecom sends it itself.** it does not go to the default sms app - tried at the
     * emulator on 05.09.2026, where `RespondViaSmsManager` reported "Couldn't send SMS
     * message: Invalid SubId: -1", so it failed only for the missing sim. with a sim the
     * message leaves at once.
     *
     * that makes this a place where something goes out, and the hand movement it hangs on is
     * the row that carries the very sentence it will send. see OutgoingTest.
     */
    fun rejectWith(text: String) = runCatching { current?.reject(true, text) }
    fun hangUp() = runCatching { current?.disconnect() }
    fun hold() = runCatching { current?.hold() }
    fun unhold() = runCatching { current?.unhold() }

    /** back to the held call; the system holds the running one itself, in the right order. */
    fun switchCall() = runCatching { other?.unhold() }

    /**
     * the two calls into one. gsm names the partner (`conferenceableCalls`), others only say
     * they can merge whatever they hold (`CAPABILITY_MERGE_CONFERENCE`).
     */
    fun merge() = runCatching {
        val running = current ?: return@runCatching
        val held = other
        if (held != null && held in running.conferenceableCalls) running.conference(held)
        else running.mergeConference()
    }

    /**
     * one person out of a conference, the rest stay on the line. telecom passes it to the
     * network, which may refuse; then the member stays and the screen says so.
     */
    fun hangUpMember(index: Int) = runCatching {
        members.getOrNull(index)?.disconnect() ?: error("no member $index")
    }

    fun playDigit(digit: Char) = runCatching {
        current?.playDtmfTone(digit)
        current?.stopDtmfTone()
    }

    fun setMuted(muted: Boolean) = runCatching { service?.setMuted(muted) }

    fun setSpeaker(on: Boolean) =
        setRoute(if (on) AudioRoute.SPEAKER else AudioRoute.EARPIECE)

    fun setRoute(route: AudioRoute) = runCatching {
        service?.setAudioRoute(AudioRoutes.toTelecom(route))
    }
}
