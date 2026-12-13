package dev.kicker.hometiles.contacts

import dev.kicker.hometiles.Quelltext
import org.junit.Assert.assertTrue
import org.junit.Test

/** a contact tile that asks offers no message to a landline when texts go to mobiles only (issue #22). */
class LandlineTileTest {

    private val source = Quelltext.withoutComments("dev/kicker/hometiles/MainActivity.kt")

    @Test
    fun `the tap looks up the kind of number`() {
        val ask = Quelltext.cut(source, "ContactMode.ASK -> {", "contactChoice.value = action")
        assertTrue("messagesToMobileOnly" in ask)
        assertTrue("NumberKind.takesTexts(CallerName.type(" in ask)
    }

    @Test
    fun `the question hides the message row for it`() {
        assertTrue("offerSms = contactTakesTexts.value" in source)
        val row = Quelltext.cut(source, "if (offerSms) {", "R.string.tap_to_close")
        assertTrue("R.string.contacts_action_sms" in row)
    }
}
