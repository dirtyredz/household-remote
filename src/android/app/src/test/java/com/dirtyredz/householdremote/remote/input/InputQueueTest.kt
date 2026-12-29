package com.dirtyredz.householdremote.remote.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputQueueTest {
    @Test fun gridLimitCountsAllEntriesAndRejectsTheWholeBatch() {
        val queue = InputQueue()
        val press = InputEntry.Grid("press", null, 0L)
        repeat(16) { assertTrue(queue.add(InputEntry.Key("key"))) }
        assertFalse(queue.add(InputEntry.Launch("overflow")))
        assertTrue(queue.snapshot("text"))
        assertTrue(queue.grid(List(8192 - 18) { press }))
        assertFalse(queue.grid(listOf(press, press)))
        assertTrue(queue.grid(listOf(press)))
        assertFalse(queue.grid(listOf(press)))
        assertTrue(queue.end("reserved"))
    }

    @Test fun typedControlsKeepTheirOrderAndShareTheBound() {
        val queue = InputQueue(controlLimit = 2)
        val key = InputEntry.Key("key")
        val launch = InputEntry.Launch("launch")
        assertTrue(queue.add(key))
        assertTrue(queue.add(launch))
        assertFalse(queue.add(InputEntry.Key("overflow")))
        assertEquals(key, queue.removeFirst())
        assertEquals(launch, queue.removeFirst())
    }

    @Test fun snapshotReplacesOnlyTheUnsentTailAndEndIsABarrier() {
        val queue = InputQueue()
        assertTrue(queue.snapshot("a"))
        assertTrue(queue.snapshot("ab"))
        assertTrue(queue.end("end"))
        assertFalse(queue.snapshot("blocked"))
        assertFalse(queue.end("duplicate"))
        assertEquals("ab", queue.removeFirst().frame)
        assertEquals(InputEntry.End("end"), queue.removeFirst())
        assertTrue(queue.snapshot("new session"))
    }

    @Test fun keyBetweenSnapshotsKeepsItsQueuePosition() {
        val queue = InputQueue()
        assertTrue(queue.snapshot("a"))
        assertTrue(queue.add(InputEntry.Key("X")))
        assertTrue(queue.snapshot("ab"))

        assertEquals("a", queue.removeFirst().frame)
        assertEquals(InputEntry.Key("X"), queue.removeFirst())
        assertEquals("ab", queue.removeFirst().frame)
    }

    @Test fun launchBetweenSnapshotsKeepsItsQueuePosition() {
        val queue = InputQueue()
        assertTrue(queue.snapshot("a"))
        assertTrue(queue.add(InputEntry.Launch("launch")))
        assertTrue(queue.snapshot("ab"))

        assertEquals("a", queue.removeFirst().frame)
        assertEquals(InputEntry.Launch("launch"), queue.removeFirst())
        assertEquals("ab", queue.removeFirst().frame)
    }

    @Test fun adjacentSnapshotsStillCoalesce() {
        val queue = InputQueue()
        assertTrue(queue.snapshot("a"))
        assertTrue(queue.snapshot("ab"))

        assertEquals("ab", queue.removeFirst().frame)
        assertFalse(queue.isNotEmpty)
    }

    @Test fun discardingTextPreservesControlsAndRemovesTheEndBarrier() {
        val queue = InputQueue()
        val key = InputEntry.Key("key")
        val launch = InputEntry.Launch("launch")
        queue.add(key)
        queue.snapshot("text")
        queue.end("end")
        queue.add(launch)
        queue.discardText()
        assertEquals(key, queue.removeFirst())
        assertEquals(launch, queue.removeFirst())
        assertTrue(queue.snapshot("fresh"))
    }
}
