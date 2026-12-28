package com.dirtyredz.householdremote.remote.input

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KeyDispatcherTest {
    @Test fun inputIsImmediateAndNeverReplayedAfterCancellation() = runTest {
        val sent = mutableListOf<String>()
        val dispatcher = KeyDispatcher(this, {
            sent += it
            true
        }, {})
        dispatcher.start()
        dispatcher.tap("KEY_UP")
        runCurrent()
        assertEquals(1, sent.size)
        dispatcher.tap("KEY_DOWN")
        dispatcher.cancel()
        dispatcher.start()
        runCurrent()
        assertEquals(1, sent.size)
        dispatcher.cancel()
    }
}
