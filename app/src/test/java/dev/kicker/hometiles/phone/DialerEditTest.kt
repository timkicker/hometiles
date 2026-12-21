package dev.kicker.hometiles.phone

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** editing a number on the keypad (issues #36 and #39). */
class DialerEditTest {

    private val dialer = Quelltext.withoutComments("dev/kicker/hometiles/phone/DialerActivity.kt")
    private val keypad = Quelltext.withoutComments("dev/kicker/hometiles/ui/BigKeypad.kt")

    @Test
    fun `holding delete empties the number and says so`() {
        assertTrue("delete has no long press.", "onLongClick = onClear," in keypad)
        assertTrue("holding delete is silent to talkback.", "stringResource(R.string.keypad_clear)" in keypad)
        assertTrue("the dialer does not clear on a held delete.", "onClear = { typed = \"\" }," in dialer)
    }

    @Test
    fun `copy and paste sit behind a visible button`() {
        assertTrue("onNumberChoice = { numberChoice = true }," in dialer)
        assertTrue("NumberChoice(" in dialer)
        assertTrue("the button beside the number has no name.", "onClickLabel = choiceLabel" in dialer)
    }

    @Test
    fun `the last number is put in and never dialled by one touch`() {
        val row = Quelltext.cut(dialer, "val redial = lastDialed", ") else BigRow(")
        assertTrue("onClick = { onRedial(redial) }" in row)
        assertFalse("the redial row dials at once.", "onCall" in row || Regex("\\bdial\\(").containsMatchIn(row))
        assertTrue("onRedial = { typed = it }," in dialer)
    }

    /** the call log offers writing too, and only opens the messages app (issue #39). */
    @Test
    fun `the call log question offers a message`() {
        val dialer = Quelltext.withoutComments("dev/kicker/hometiles/phone/DialerActivity.kt")
        val question = Quelltext.cut(dialer, "if (pendingCall != null) {", "return")
        assertTrue("onClick = onMessage," in question)
        val wiring = Quelltext.cut(dialer, "onMessage = {", "},")
        assertTrue("Intents.sms(this@DialerActivity, chosen)" in wiring)
        assertFalse("SmsManager" in wiring || "sendTextMessage" in wiring)
    }

    /** asked before the window has focus, android says the clipboard is empty. */
    @Test
    fun `the paste button asks again once the window has focus`() {
        val dialer = Quelltext.withoutComments("dev/kicker/hometiles/phone/DialerActivity.kt")
        assertTrue("var canPaste by remember(resumes.intValue, focusGains.intValue)" in dialer)
        assertTrue("if (hasFocus) focusGains.intValue++" in dialer)
    }

    /** the keypad must not move between the first and the second key (emulator, 21.12.2026). */
    @Test
    fun `the call row keeps the height of the last number row`() {
        assertEquals(2, Regex("""weight\(1f\)\.then\(keepHeight\)""").findAll(dialer).count())
        assertTrue("if (seen > rowHeight) rowHeight = seen" in dialer)
    }
}
