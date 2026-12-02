package dev.kicker.hometiles.phone

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * the member list ends the call with that member, not the conference (user mail
 * 02.12.2026). a slip here hangs up on everybody.
 */
class MemberHangUpTest {

    private val repository = File("../core/system/src/main/kotlin/dev/kicker/hometiles/phone/InCallRepository.kt").readText()
    private val service = Quelltext.withoutComments("dev/kicker/hometiles/phone/BigInCallService.kt")
    private val screen = Quelltext.withoutComments("dev/kicker/hometiles/phone/InCallActivity.kt")

    @Test
    fun `the member is disconnected, not the call`() {
        val body = Quelltext.cut(repository, "fun hangUpMember(", "fun playDigit(")
        assertTrue("members.getOrNull(index)?.disconnect()" in body)
        assertTrue("current" !in body)
    }

    @Test
    fun `names and calls come from the same list`() {
        assertTrue("members = removable(call).map(::nameOf)" in service)
        assertTrue("members = removable(call)," in service)
    }

    @Test
    fun `only members the network lets go get a row`() {
        val removable = Quelltext.cut(service, "private fun removable(")
        assertTrue("CAPABILITY_DISCONNECT_FROM_CONFERENCE" in removable)
    }

    @Test
    fun `a tap in the list hangs up that member`() {
        val choice = Quelltext.cut(screen, "if (memberChoice && current.members.size >= 2)", "if (audioChoice)")
        assertTrue("InCallRepository.hangUpMember(index)" in choice)
        assertTrue("InCallRepository.hangUp()" !in choice)
    }
}
