package com.dirtyredz.householdremote.ui.settings

import com.dirtyredz.householdremote.remote.messages.LoggedMessage
import com.dirtyredz.householdremote.remote.messages.LoggedMessage.Direction
import com.dirtyredz.householdremote.remote.messages.LoggedMessage.Frame
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class TvMessageFormatterTest {
    @Test fun displayAndCopyUseTheSamePrettyFramesAndNotices() {
        val entries = listOf(
            Frame("1", Direction.Incoming, Json.parseToJsonElement("""{"event":"ready"}""")),
            Frame("2", Direction.Incoming, null),
            Frame("3", Direction.Outgoing, Json.parseToJsonElement("""{"Cmd":"YWI="}"""), "ab"),
            Frame("4", Direction.Outgoing, Json.parseToJsonElement("{}"), gridTarget = "h"),
            LoggedMessage.IgnoredGridCharacter("5"),
            LoggedMessage.Reconnected("6")
        )
        val expected = listOf(
            "1 IN\n{\n    \"event\": \"ready\"\n}",
            "2 IN\n[redacted non-JSON message]",
            "3 OUT (socket attempt)\n{\n    \"Cmd\": \"YWI=\"\n}\nDecoded text: ab",
            "4 OUT (socket attempt; grid: h)\n{}",
            "5 grid: unsupported character ignored",
            "6 — reconnected —"
        )
        val displayed = entries.map(TvMessageFormatter::display)
        assertEquals(expected, displayed)
        assertEquals(expected.joinToString("\n\n"), TvMessageFormatter.clipboard(displayed))
        assertEquals("", TvMessageFormatter.clipboard(emptyList()))
    }
}
