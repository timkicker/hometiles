package dev.kicker.hometiles.contacts

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertTrue
import org.junit.Test

/** from the contact list straight to the keys (issue #23). */
class KeypadFromContactsTest {

    private val source = Quelltext.withoutComments("dev/kicker/hometiles/contacts/ContactsActivity.kt")

    @Test
    fun `the list has a keypad row`() {
        val row = Quelltext.cut(source, "R.string.contacts_keypad", "R.string.contacts_new")
        assertTrue("onClick = onKeypad" in row)
    }

    @Test
    fun `it goes back to an open keypad instead of stacking one`() {
        val start = Quelltext.cut(source, "onKeypad = {", "keyFirst")
        assertTrue("DialerActivity::class.java" in start)
        assertTrue("FLAG_ACTIVITY_REORDER_TO_FRONT" in start)
    }
}
