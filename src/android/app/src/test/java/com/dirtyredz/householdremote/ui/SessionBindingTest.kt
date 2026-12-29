package com.dirtyredz.householdremote.ui

import com.dirtyredz.householdremote.discovery.SsdpDiscovery
import com.dirtyredz.householdremote.discovery.TvProbe
import com.dirtyredz.householdremote.inventory.Household
import com.dirtyredz.householdremote.inventory.Tv
import com.dirtyredz.householdremote.remote.ConnectionFailure
import com.dirtyredz.householdremote.remote.ConnectionState
import com.dirtyredz.householdremote.remote.SamsungProtocol
import com.dirtyredz.householdremote.remote.TransportEvents
import com.dirtyredz.householdremote.remote.TransportSocket
import com.dirtyredz.householdremote.remote.TvTransport
import com.dirtyredz.householdremote.security.Credential
import com.dirtyredz.householdremote.security.Credentials
import com.dirtyredz.householdremote.ui.typing.TypingLayout
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionBindingTest {
    private val room = Tv("room", "Room", "TV", "AA:BB:CC:DD:EE:FF", "192.168.1.5")
    private val other = Tv("other", "Other", "TV", "AA:BB:CC:DD:EE:11", "192.168.1.6")
    private val hosts = mutableListOf<String>()
    private val frames = mutableListOf<String>()
    private val checks = mutableListOf<String>()
    private lateinit var events: TransportEvents
    private lateinit var model: RemoteViewModel
    private val waking = CompletableDeferred<String>()
    private val awake = CompletableDeferred<Tv>()
    private val probe = object : TvProbe {
        override suspend fun probe(ip: String): Tv {
            waking.complete(ip)
            return withContext(NonCancellable) { awake.await() }
        }
    }
    private val credentials = object : Credentials {
        override fun get(identity: String) = Credential("saved", "pin")
        override fun put(identity: String, credential: Credential) = Unit
        override fun remove(identity: String) = error("Unexpected pairing")
    }
    private val transport = TvTransport { url, _, _, listener ->
        hosts += url.host
        events = listener
        object : TransportSocket {
            override val observedPin = "pin"
            override fun send(text: String) = frames.add(text)
            override fun cancel() = Unit
        }
    }

    @Before fun start() {
        Dispatchers.setMain(StandardTestDispatcher())
        model = createModel(TypingLayout.Shared)
    }

    private fun createModel(layout: TypingLayout) = startedModel(
        probe,
        SsdpDiscovery(probe, { error("Unexpected scan") }, { error("Unexpected socket") }),
        FakeWifiMonitor(true),
        FakeHouseholds(Household(listOf(room, other), room.id)),
        credentials,
        transport,
        layout,
        checks::add
    )

    @After fun stop() {
        model.stop()
        Dispatchers.resetMain()
    }

    private fun TestScope.ready() {
        events.message("""{"event":"ms.channel.connect","data":{}}""")
        runCurrent()
        assertTrue(model.state.value.ready)
    }

    @Test fun sharedImeUpgradesManualInputAndPhoneCloseReservesOneEnd() = runTest {
        events.message("""{"event":"ms.remote.imeStart"}""")
        events.message("""{"event":"ms.remote.imeEnd"}""")
        ready()
        assertFalse(model.state.value.keyboardOpen)
        model.openKeyboard()
        events.message("""{"event":"ms.remote.imeEnd"}""")
        runCurrent()
        assertFalse(model.state.value.keyboardOpen)
        assertTrue(frames.isEmpty())

        model.openKeyboard()
        repeat(2) { events.message("""{"event":"ms.remote.imeStart"}""") }
        runCurrent()
        assertTrue(model.state.value.keyboardVisible)
        model.openKeyboard()
        repeat(16) { model.tap("KEY_UP") }
        model.sendText("a1")
        model.closeKeyboard()
        assertFalse(model.state.value.keyboardOpen)
        runCurrent()
        assertEquals(
            List(16) { SamsungProtocol.key("KEY_UP") } +
                SamsungProtocol.text("a1") + SamsungProtocol.inputEnd(),
            frames
        )
    }

    @Test fun savedJellyfinIgnoresImeUntilLayoutChange() = runTest {
        model.stop()
        model = createModel(TypingLayout.Jellyfin)
        ready()
        events.message("""{"event":"ms.remote.imeStart"}""")
        runCurrent()
        assertFalse(model.state.value.keyboardOpen)
        model.openKeyboard()
        events.message("""{"event":"ms.remote.imeStart"}""")
        events.message("""{"event":"ms.remote.imeEnd"}""")
        runCurrent()
        assertTrue(model.state.value.keyboardVisible)
        model.sendText("h")
        advanceTimeBy(801)
        assertEquals(listOf("KEY_DOWN", "KEY_ENTER").map(SamsungProtocol::key), frames)
        model.setTypingLayout(TypingLayout.Shared)
        assertFalse(model.state.value.keyboardOpen)
        events.message("""{"event":"ms.remote.imeStart"}""")
        runCurrent()
        assertTrue(model.state.value.keyboardVisible)
    }

    @Test fun selectionBackgroundAndRecoveryNeverReopenTyping() = runTest {
        ready()
        model.openKeyboard()
        model.sendText("h")
        model.select(other)
        ready()
        assertFalse(model.state.value.keyboardOpen)
        model.openKeyboard()
        model.sendText("h")
        model.stop()
        model.start()
        ready()
        assertFalse(model.state.value.keyboardOpen)
        model.openKeyboard()
        events.closed()
        runCurrent()
        assertFalse(model.state.value.keyboardOpen)
        advanceTimeBy(1_001)
        ready()
        assertFalse(model.state.value.keyboardVisible)
        assertTrue(frames.isEmpty())
    }

    @Test fun firstReadyStartsInputAndChecksAppsOnce() = runTest {
        runCurrent()
        assertTrue(checks.isEmpty())
        ready()
        events.message("""{"event":"ms.channel.connect","data":{}}""")
        model.tap("KEY_UP")
        runCurrent()
        assertEquals(listOf(room.ip), checks)
        assertEquals(listOf(SamsungProtocol.key("KEY_UP")), frames)
    }

    private fun TestScope.holdKey() {
        ready()
        events.closed()
        runCurrent()
        assertEquals(ConnectionState.Reconnecting, model.state.value.connection.state)
        model.tap("KEY_UP")
    }

    @Test fun terminalOfflineDiscardsHeldKey() = runTest {
        holdKey()
        advanceTimeBy(1_001)
        events.failed(ConnectionFailure.ProtocolError)
        runCurrent()
        assertEquals(ConnectionState.Offline, model.state.value.connection.state)
        model.start()
        ready()
        assertTrue(frames.isEmpty())
    }

    @Test fun selectionDiscardsHeldKey() = runTest {
        holdKey()
        model.select(other)
        ready()
        assertTrue(frames.isEmpty())
    }

    @Test fun backgroundDiscardsHeldKey() = runTest {
        holdKey()
        model.stop()
        model.start()
        ready()
        assertTrue(frames.isEmpty())
    }

    @Test fun standbySendsOnceAndSuppressesRecovery() = runTest {
        ready()
        model.openKeyboard()
        model.togglePower()
        assertFalse(model.state.value.keyboardOpen)
        events.closed()
        advanceTimeBy(90_001)
        assertEquals(listOf(SamsungProtocol.key("KEY_POWER")), frames)
        assertEquals(ConnectionState.Offline, model.state.value.connection.state)
        assertEquals(listOf(room.ip), hosts)
    }

    @Test fun lateWakeCannotReconnectPreviousSelection() = runTest {
        model.togglePower()
        runCurrent()
        assertEquals(room.ip, waking.await())
        model.select(other)
        awake.complete(room)
        ready()
        assertEquals(listOf(room.ip, other.ip), hosts)
    }
}
