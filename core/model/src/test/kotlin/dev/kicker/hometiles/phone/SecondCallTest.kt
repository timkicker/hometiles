package dev.kicker.hometiles.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** a second call rings while one runs (issue #37). */
class SecondCallTest {

    private fun ringing(hasOther: Boolean) = CallView(
        status = CallStatus.RINGING,
        number = "+447700900123",
        name = null,
        startedAtMillis = null,
        hasOther = hasOther,
    )

    @Test
    fun `while one runs the screen asks what happens to it`() {
        assertEquals(
            listOf(
                CallAction.HOLD_AND_ANSWER,
                CallAction.END_AND_ANSWER,
                CallAction.REJECT,
                CallAction.REJECT_WITH_TEXT,
            ),
            CallActions.availableFor(ringing(hasOther = true)),
        )
    }

    @Test
    fun `alone a call is simply answered`() {
        val actions = CallActions.availableFor(ringing(hasOther = false))
        assertTrue(CallAction.ANSWER in actions)
        assertTrue(CallAction.END_AND_ANSWER !in actions && CallAction.HOLD_AND_ANSWER !in actions)
    }
}
