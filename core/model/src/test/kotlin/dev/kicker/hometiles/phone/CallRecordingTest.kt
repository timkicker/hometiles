package dev.kicker.hometiles.phone

import dev.kicker.hometiles.data.PhoneConfig
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** when a call is recorded and what the file is called (Tim, 14.12.2026). */
class CallRecordingTest {

    private val start = LocalDateTime.of(2026, 12, 14, 15, 3, 20)

    @Test
    fun `nothing is recorded unless asked`() {
        assertFalse(PhoneConfig().recordCalls)
    }

    @Test
    fun `every call starts once taken and never while ringing`() {
        val started = CallStatus.entries.filter { CallRecording.startsByItself(true, it) }
        assertEquals(listOf(CallStatus.ACTIVE), started)
        assertTrue(CallStatus.entries.none { CallRecording.startsByItself(false, it) })
    }

    @Test
    fun `a held call keeps the button so a recording can be stopped`() {
        val offered = CallStatus.entries.filter { CallRecording.offeredFor(it) }.toSet()
        assertEquals(setOf(CallStatus.ACTIVE, CallStatus.HOLDING), offered)
    }

    @Test
    fun `the file name sorts by time and carries who`() {
        assertEquals("2026-12-14 15-03-20 Anna Berger.m4a", CallRecording.fileName(start, "Anna Berger"))
        assertEquals("2026-12-14 15-03-20 +447700900123.m4a", CallRecording.fileName(start, "+447700900123"))
    }

    @Test
    fun `a name cannot break the path`() {
        val name = CallRecording.fileName(start, "../a/b:c*\n")
        assertFalse(name.dropLast(4).any { it in "/\\:*?\"<>|\n" })
        assertEquals("2026-12-14 15-03-20.m4a", CallRecording.fileName(start, " / "))
    }
}
