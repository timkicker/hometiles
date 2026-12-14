package dev.kicker.hometiles.phone

import org.junit.Assert.assertEquals
import org.junit.Test

/** which calls the home screen leads back to (Tim, 14.12.2026). */
class CallWayBackStatusTest {

    @Test
    fun `a call that is on the line or on its way gets the way back`() {
        val offered = CallStatus.entries.filter { CallActions.offersWayBack(it) }.toSet()
        assertEquals(
            setOf(CallStatus.ACTIVE, CallStatus.HOLDING, CallStatus.DIALING, CallStatus.CONNECTING),
            offered,
        )
    }
}
