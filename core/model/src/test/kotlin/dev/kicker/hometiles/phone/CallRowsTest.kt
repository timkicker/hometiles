package dev.kicker.hometiles.phone

import org.junit.Assert.assertEquals
import org.junit.Test

/** how the call actions stand on the screen: the full rows, then the halves as one block. */
class CallRowsTest {

    private fun view(status: CallStatus, muted: Boolean = false) = CallView(
        status = status,
        number = "+447700900123",
        name = null,
        startedAtMillis = null,
        muted = muted,
    )

    @Test
    fun `a running call has hang up and keypad wide on top and the halves below`() {
        val rows = CallActions.inRows(CallActions.availableFor(view(CallStatus.ACTIVE)), recordOffered = true)
        assertEquals(
            listOf(
                listOf(CallAction.HANG_UP),
                listOf(CallAction.KEYPAD),
                listOf(CallAction.MUTE, CallAction.SPEAKER),
                listOf(CallAction.HOLD),
            ),
            rows,
        )
    }

    @Test
    fun `while dialing mute stays left of the sound`() {
        val rows = CallActions.inRows(CallActions.availableFor(view(CallStatus.DIALING, muted = true)))
        assertEquals(listOf(listOf(CallAction.HANG_UP), listOf(CallAction.UNMUTE, CallAction.SPEAKER)), rows)
    }

    @Test
    fun `a ringing call pairs nothing`() {
        val actions = CallActions.availableFor(view(CallStatus.RINGING))
        assertEquals(actions.map { listOf(it) }, CallActions.inRows(actions))
    }

    @Test
    fun `a call ringing in while the keypad is open still offers answer and reject`() {
        val ringing = view(CallStatus.RINGING)
        assertEquals(CallActions.availableFor(ringing), CallActions.whileKeypad(ringing))
        assertEquals(false, CallActions.keypadFits(ringing))
    }
}
