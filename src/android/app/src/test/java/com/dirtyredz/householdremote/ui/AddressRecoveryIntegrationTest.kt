package com.dirtyredz.householdremote.ui

import com.dirtyredz.householdremote.discovery.MulticastLockHandle
import com.dirtyredz.householdremote.discovery.SsdpDiscovery
import com.dirtyredz.householdremote.discovery.SsdpReply
import com.dirtyredz.householdremote.discovery.SsdpSocket
import com.dirtyredz.householdremote.discovery.TvProbe
import com.dirtyredz.householdremote.inventory.Household
import com.dirtyredz.householdremote.inventory.HouseholdImport
import com.dirtyredz.householdremote.inventory.Tv
import com.dirtyredz.householdremote.remote.ConnectionState
import com.dirtyredz.householdremote.remote.PairedPeer
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddressRecoveryIntegrationTest {
    private val room = Tv("room", "Room", "TV", "AA:BB:CC:DD:EE:FF", "192.168.1.5")
    private val other = Tv("other", "Other", "TV", "AA:BB:CC:DD:EE:11", "192.168.1.6")
    private val moved = room.copy(ip = "192.168.1.9")
    private val inventory = FakeHouseholds(Household(listOf(room, other), room.id))
    private val peer = PairedPeer(room)
    private val checks = Channel<String>(Channel.UNLIMITED)
    private var scans = 0
    private val lock = object : MulticastLockHandle {
        override fun acquire() {
            scans++
        }
        override fun release() = Unit
    }
    private val probe = object : TvProbe {
        override suspend fun probe(ip: String) =
            if (ip == other.ip) other.copy(model = "Ignored") else moved.copy(model = "New")
    }

    private fun model(): RemoteViewModel {
        val socket = object : SsdpSocket {
            val replies = listOf(other.ip, moved.ip).iterator()
            override fun send(payload: ByteArray) = Unit
            override fun receive(timeoutMs: Int): SsdpReply? {
                if (replies.hasNext()) return SsdpReply(replies.next(), "Samsung")
                Thread.sleep(10)
                return null
            }
            override fun close() = Unit
        }
        val discovery = SsdpDiscovery(probe, { lock }, { socket }, windowMs = 100)
        return startedModel(probe, discovery, FakeWifiMonitor(true), inventory, peer, peer) {
            checks.trySend(it)
        }
    }

    @Test fun pinnedReconnectUpdatesSelectionBeforeAppChecksAndSurvivesReload() = runBlocking {
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        try {
            withTimeout(10_000) {
                val model = model()
                val initial = model.state.value
                assertEquals(ConnectionState.Connecting, initial.connection.state)
                peer.attempts.receive().closed()
                model.state.first { it.connection.state == ConnectionState.Reconnecting }
                val candidate = peer.attempts.receive()
                assertEquals(listOf(room.ip, moved.ip), peer.hosts)
                assertEquals(0, inventory.saves)
                repeat(2) { candidate.message("""{"event":"ms.channel.connect","data":{}}""") }
                assertEquals(moved.ip, checks.receive())
                model.start()
                assertEquals(ConnectionState.Connected, model.state.value.connection.state)
                assertEquals(moved, model.state.value.selected)
                assertEquals(listOf(moved, other), model.state.value.tvs)
                assertEquals(initial.message, model.state.value.message)
                model.stop()

                val reloaded = model()
                assertEquals(moved, reloaded.state.value.selected)
                assertEquals(listOf(room.ip, moved.ip, moved.ip), peer.hosts)
                assertEquals(1, inventory.saves)
                assertEquals(1, scans)
                reloaded.stop()
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun addressImportedWhileCandidateConnectsIsKeptAndFollowed() = runBlocking {
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        try {
            withTimeout(10_000) {
                val imported = room.copy(ip = "192.168.1.20")
                val model = model()
                peer.attempts.receive().closed()
                val candidate = peer.attempts.receive()
                val manifest = Household(listOf(imported))
                model.importManifest(HouseholdImport.json.encodeToString(manifest))
                model.state.first { it.selected?.ip == imported.ip }
                candidate.message("""{"event":"ms.channel.connect","data":{}}""")
                yield() // the session handles the connect event
                assertEquals(imported.ip, inventory.load().tvs.first { it.mac == room.mac }.ip)
                val followed = peer.attempts.receive()
                assertEquals(listOf(room.ip, moved.ip, imported.ip), peer.hosts)
                followed.message("""{"event":"ms.channel.connect","data":{}}""")
                assertEquals(imported.ip, checks.receive())
                assertEquals(ConnectionState.Connected, model.state.value.connection.state)
                assertEquals(imported.ip, inventory.load().tvs.first { it.mac == room.mac }.ip)
                assertEquals(1, inventory.saves)
                model.stop()
            }
        } finally {
            Dispatchers.resetMain()
        }
    }
}
