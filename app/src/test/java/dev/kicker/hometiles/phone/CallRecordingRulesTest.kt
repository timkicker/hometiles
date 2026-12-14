package dev.kicker.hometiles.phone

import dev.kicker.hometiles.Quelltext
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * call recording (Tim, 14.12.2026). android hands a normal app silence during a call; only
 * an app with an accessibility service gets `VOICE_RECOGNITION`. see `CallRecording`.
 */
class CallRecordingRulesTest {

    private val recorder = Quelltext.withoutComments("dev/kicker/hometiles/phone/CallRecorder.kt")
    private val service = Quelltext.withoutComments("dev/kicker/hometiles/phone/BigInCallService.kt")
    private val screen = Quelltext.withoutComments("dev/kicker/hometiles/phone/InCallActivity.kt")

    @Test
    fun `the recorder uses the one source android allows during a call`() {
        assertTrue("not VOICE_RECOGNITION.", "AudioSource.VOICE_RECOGNITION" in recorder)
        listOf("AudioSource.MIC", "AudioSource.VOICE_CALL", "AudioSource.VOICE_COMMUNICATION").forEach {
            assertFalse("$it records silence or needs a system app.", it in recorder)
        }
    }

    @Test
    fun `the accessibility part sees nothing`() {
        val xml = File("src/main/res/xml/call_record_access.xml").readText()
        assertTrue("it could read the screen.", "android:canRetrieveWindowContent=\"false\"" in xml)
        assertFalse("it listens to events.", "accessibilityEventTypes" in xml)
        val access = Quelltext.withoutComments("dev/kicker/hometiles/phone/CallRecordAccess.kt")
        assertTrue("it reacts to events.", "onAccessibilityEvent(event: AccessibilityEvent?) = Unit" in access)
    }

    @Test
    fun `the setup check asks for the real service`() {
        assertEquals(CallRecordAccess::class.java.name, CallRecordSetup.SERVICE)
    }

    @Test
    fun `the recording ends with the last call`() {
        val removed = Quelltext.cut(service, "override fun onCallRemoved(call: Call)", "override fun onDestroy")
        val empty = Quelltext.cut(removed, "if (calls.isEmpty())", "} else")
        assertTrue("the recording runs on after the last call.", "CallRecorder.stop(this)" in empty)
        val destroy = Quelltext.cut(service, "override fun onDestroy()", "override fun ")
        assertTrue("the recording runs on after telecom let go.", "CallRecorder.stop(this)" in destroy)
    }

    @Test
    fun `record every call follows the setting`() {
        val changed = Quelltext.cut(service, "override fun onStateChanged(call: Call, state: Int)", "override fun onDetailsChanged")
        assertTrue("a call that is taken is never checked.", "recordByItself(call)" in changed)
        val byItself = Quelltext.cut(service, "private fun recordByItself(call: Call)", "private fun ")
        assertTrue("the setting is not read.", "phone.recordCalls" in byItself)
        assertTrue("the decision is not CallRecording's.", "CallRecording.startsByItself(" in byItself)
    }

    @Test
    fun `record shares the hold row instead of adding one`() {
        val rows = Quelltext.cut(screen, "CallActions.inRows(rows, CallRecording.offeredFor(current.status)).forEach { line ->", "if (beside)")
        assertTrue("record is not beside hold.", "line.single() in CallRecording.SHARES_ROW_WITH" in rows && "RecordRow(" in rows)
        assertFalse("record became a row of its own.", "CallAction.RECORD" in screen)
        assertTrue("hold is not in the shared row.", CallAction.HOLD in CallRecording.SHARES_ROW_WITH)
    }

    @Test
    fun `a running recording has its own colour, not hang up or the accent`() {
        val record = Quelltext.cut(screen, "private fun RecordRow(", "private fun HalfRow(")
        assertTrue("recording has no colour of its own.", "palette.surfaceRecord" in record)
        assertFalse("recording looks like hang up.", "surfaceDanger" in record)
        assertFalse("recording takes the accent, which can read as green.", "surfaceAccent" in record)
    }

    @Test
    fun `stop names the recording`() {
        // a bare "Stop" beside hold read as ending the call (tim, 14.12.2026).
        val bare = java.io.File("src/main/res").listFiles()!!
            .filter { it.name.startsWith("values") }
            .mapNotNull { dir ->
                val strings = java.io.File(dir, "strings.xml").takeIf { it.exists() }?.readText()
                val stop = strings?.let {
                    Regex("<string name=\"call_record_stop\">([^<]*)</string>").find(it)?.groupValues?.get(1)
                }
                stop?.takeIf { ' ' !in it.trim() }?.let { "${dir.name}: $it" }
            }
        assertEquals("one word cannot say what it stops.", emptyList<String>(), bare)
    }
}
