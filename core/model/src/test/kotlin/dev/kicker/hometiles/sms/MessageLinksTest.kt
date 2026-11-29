package dev.kicker.hometiles.sms

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageLinksTest {

    @Test
    fun `finds web addresses in a message`() {
        assertEquals(
            listOf("https://example.org/a?b=1", "www.example.com"),
            MessageLinks.find("look at https://example.org/a?b=1 and www.example.com."),
        )
    }

    @Test
    fun `the full stop of the sentence is not part of the address`() {
        assertEquals(listOf("https://example.org/x"), MessageLinks.find("see https://example.org/x."))
        assertEquals(listOf("https://example.org"), MessageLinks.find("(https://example.org)"))
    }

    @Test
    fun `plain text has no links`() {
        assertEquals(emptyList<String>(), MessageLinks.find("on my way, 10 min"))
        assertEquals(emptyList<String>(), MessageLinks.find("mail me at someone@example.org"))
    }

    @Test
    fun `no more rows than fit`() {
        val many = (1..6).joinToString(" ") { "https://example.org/$it" }
        assertEquals(MessageLinks.MAX, MessageLinks.find(many).size)
    }

    @Test
    fun `www gets a scheme the browser understands`() {
        assertEquals("https://www.example.com", MessageLinks.openable("www.example.com"))
        assertEquals("http://example.org", MessageLinks.openable("http://example.org"))
    }
}
