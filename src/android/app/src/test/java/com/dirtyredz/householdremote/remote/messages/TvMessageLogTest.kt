package com.dirtyredz.householdremote.remote.messages

import com.dirtyredz.householdremote.remote.SamsungProtocol
import com.dirtyredz.householdremote.remote.messages.LoggedMessage.Direction
import com.dirtyredz.householdremote.remote.messages.LoggedMessage.Frame
import java.util.Base64
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvMessageLogTest {
    @Test fun gridAttemptsIncludeKeyAndTargetWithoutUnsupportedText() {
        val log = TvMessageLog { "now" }
        log.gridPress(SamsungProtocol.key("KEY_DOWN"), "h")
        log.gridPress(SamsungProtocol.key("KEY_ENTER"), "h")
        log.ignoredGridCharacter()
        assertEquals("h", (log.entries.value[0] as Frame).gridTarget)
        assertTrue((log.entries.value[0] as Frame).json.toString().contains("KEY_DOWN"))
        assertTrue((log.entries.value[1] as Frame).json.toString().contains("KEY_ENTER"))
        assertEquals(LoggedMessage.IgnoredGridCharacter("now"), log.entries.value[2])
    }

    @Test fun redactsNestedIdentityAndKeepsEventEnvelope() {
        val log = TvMessageLog { "now" }
        log.selectTv("living", listOf("Living TV"))
        log.incoming(
            """{"event":"ms.remote.imeUpdate","data":{"token":12345,"ip":"192.168.1.9","name":"Living TV","serial":"ABC123456789","nested":[{"TOKEN":"secret"}],"unknown":"another device"}}"""
        )
        val frame = log.entries.value.single() as Frame
        val text = frame.json.toString()
        for (privateValue in listOf(
            "12345",
            "192.168.1.9",
            "Living TV",
            "ABC123456789",
            "secret",
            "another device"
        )) {
            assertFalse(text.contains(privateValue))
        }
        assertTrue(text.contains("ms.remote.imeUpdate"))
        assertEquals("now", frame.time)
        assertEquals(Direction.Incoming, frame.direction)
        log.incoming("malformed token=secret")
        assertEquals(Frame("now", Direction.Incoming, null), log.entries.value.last())
    }

    @Test fun outgoingBase64CannotBypassRedactionAndHistoryIsBounded() {
        val log = TvMessageLog { "now" }
        log.selectTv("living", listOf("Living TV"))
        log.outgoing(SamsungProtocol.text("Living TV 192.168.1.9 AA:BB:CC:DD:EE:FF token=secret"))
        val frame = log.entries.value.single() as Frame
        val text = frame.json.toString()
        assertFalse(text.contains("secret"))
        val safe = "[redacted] [redacted] [redacted] [redacted]"
        assertEquals(safe, frame.decodedText)
        val cmd = frame.json!!.jsonObject["params"]!!.jsonObject["Cmd"]!!.jsonPrimitive.content
        assertEquals(safe, String(Base64.getDecoder().decode(cmd), Charsets.UTF_8))
        assertFalse(text.contains("TGl2aW5n"))
        repeat(105) { log.incoming("""{"event":"event$it"}""") }
        assertEquals(100, log.entries.value.size)
        log.selectTv("bedroom", emptyList())
        assertTrue(log.entries.value.isEmpty())
        log.outgoing(SamsungProtocol.key("KEY_HOME"))
        assertTrue(log.entries.value.isEmpty())
        log.outgoing(SamsungProtocol.key("KEY_7"))
        assertTrue((log.entries.value.single() as Frame).json.toString().contains("KEY_7"))
        log.outgoing(SamsungProtocol.text("ab"))
        val snapshot = log.entries.value.last() as Frame
        assertTrue(snapshot.json.toString().contains("YWI="))
        assertEquals("ab", snapshot.decodedText)
        log.usable()
        assertEquals("the first usable session is no reconnect", 2, log.entries.value.size)
        log.usable()
        assertEquals(3, log.entries.value.size)
        assertEquals(LoggedMessage.Reconnected("now"), log.entries.value[2])
    }

    @Test fun sameTvRefreshesRedactionAndCountsNoticesAgainstTheBound() {
        val log = TvMessageLog { "now" }
        log.selectTv("living", listOf("Old TV"))
        log.usable()
        repeat(99) { log.incoming("""{"event":"event$it"}""") }
        log.selectTv("living", listOf("New TV"))
        log.gridPress(SamsungProtocol.key("KEY_UP"), "new tv ABC123456789")
        log.ignoredGridCharacter()
        log.usable()
        val entries = log.entries.value
        assertEquals(100, entries.size)
        assertEquals("[redacted] [redacted]", (entries[97] as Frame).gridTarget)
        assertEquals(LoggedMessage.IgnoredGridCharacter("now"), entries[98])
        assertEquals(LoggedMessage.Reconnected("now"), entries[99])
    }

    @Test fun malformedSnapshotIsScrubbedAndInputEndHasNoDecodedText() {
        val log = TvMessageLog { "now" }
        log.outgoing("""{"params":{"TypeOfRemote":"SendInputString","Cmd":"!secret!"}}""")
        val frame = log.entries.value.single() as Frame
        assertEquals("[redacted]", frame.decodedText)
        assertFalse(frame.json.toString().contains("secret"))
        log.outgoing(SamsungProtocol.inputEnd())
        assertNull((log.entries.value.last() as Frame).decodedText)
    }
}
