package com.dirtyredz.householdremote.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class ImeEventsTest {
    @Test fun onlyExactTopLevelEventsMatchAndResetDiscardsDeferredStart() {
        val changes = mutableListOf<Boolean>()
        val ime = ImeEvents { changes += it }
        val nested = SamsungProtocol.event("""{"data":{"event":"ms.remote.imeStart"}}""")
        ime.received(nested.first, ready = true)
        ime.received("ms.remote.imestart", ready = true)
        ime.received("ms.remote.imeEndExtra", ready = true)
        ime.received("ms.remote.imeStart", ready = false)
        ime.reset()
        ime.connected()
        assertEquals(listOf(false), changes)
    }
}
