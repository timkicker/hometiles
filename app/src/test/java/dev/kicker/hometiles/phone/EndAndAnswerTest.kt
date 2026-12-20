package dev.kicker.hometiles.phone

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertTrue
import org.junit.Test

/** end and answer (issue #37). */
class EndAndAnswerTest {

    private val body = Quelltext.cut(
        Quelltext.withoutComments("dev/kicker/hometiles/phone/InCallRepository.kt"),
        "fun endAndAnswer()",
        "\n    }\n",
    )

    /** answered at once, telecom holds the first call instead of ending it. */
    @Test
    fun `the answer waits until the first call is gone`() {
        val waits = body.indexOf("if (state != Call.STATE_DISCONNECTED) return")
        val answers = body.indexOf("ringing.answer(0)", waits)
        assertTrue("end and answer does not wait for the end.", waits >= 0 && answers > waits)
        assertTrue(body.indexOf("running.disconnect()") > answers)
    }

    @Test
    fun `the button is wired to it`() {
        val activity = Quelltext.withoutComments("dev/kicker/hometiles/phone/InCallActivity.kt")
        assertTrue("CallAction.END_AND_ANSWER -> InCallRepository.endAndAnswer()" in activity)
    }
}
