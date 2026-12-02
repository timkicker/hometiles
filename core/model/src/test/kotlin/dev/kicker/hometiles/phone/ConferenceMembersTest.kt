package dev.kicker.hometiles.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** one person out of a merged call (user mail 02.12.2026). */
class ConferenceMembersTest {

    private fun view(members: List<String>, otherHeld: Boolean = false) = CallView(
        status = CallStatus.ACTIVE,
        number = "",
        name = null,
        startedAtMillis = 0L,
        otherName = if (otherHeld) "Sam" else null,
        otherHeld = otherHeld,
        canMerge = otherHeld,
        members = members,
    )

    @Test
    fun `a conference offers its members`() {
        assertTrue(CallAction.MEMBERS in CallActions.availableFor(view(listOf("Alex", "+447700900124"))))
    }

    @Test
    fun `an ordinary call keeps its keypad`() {
        val actions = CallActions.availableFor(view(emptyList()))
        assertTrue(CallAction.MEMBERS !in actions)
        assertTrue(CallAction.KEYPAD in actions)
    }

    @Test
    fun `a third caller waiting is merged first`() {
        // merge is the question due then; the list comes back once all are in one call.
        val actions = CallActions.availableFor(view(listOf("Alex", "Kim"), otherHeld = true))
        assertTrue(CallAction.MERGE in actions)
        assertTrue(CallAction.MEMBERS !in actions)
    }

    @Test
    fun `the list adds no row`() {
        assertEquals(
            CallActions.availableFor(view(emptyList())).size,
            CallActions.availableFor(view(listOf("Alex", "Kim"))).size,
        )
    }
}
