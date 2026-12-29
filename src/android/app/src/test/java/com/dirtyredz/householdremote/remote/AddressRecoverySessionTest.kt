package com.dirtyredz.householdremote.remote

import com.dirtyredz.householdremote.inventory.Tv
import com.dirtyredz.householdremote.remote.messages.TvMessageLog
import com.dirtyredz.householdremote.security.Credential
import com.dirtyredz.householdremote.security.Credentials
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PairedPeer(val tv: Tv) :
    Credentials,
    TvTransport {
    val attempts = Channel<TransportEvents>(Channel.UNLIMITED)
    val hosts = mutableListOf<String>()
    private var saved = Credential("saved", "pin")

    override fun get(identity: String) = saved.also { assertEquals(tv.mac, identity) }
    override fun put(identity: String, credential: Credential) {
        assertEquals(tv.mac, identity)
        assertEquals("pin", credential.certificate)
        saved = credential
    }
    override fun remove(identity: String) = error("Unexpected pairing")

    override fun open(
        url: HttpUrl,
        pinned: String?,
        pairing: Boolean,
        events: TransportEvents
    ): TransportSocket {
        assertFalse(pairing)
        assertEquals("pin", pinned)
        assertEquals(saved.token, url.queryParameter("token"))
        hosts += url.host
        attempts.trySend(events)
        return object : TransportSocket {
            override val observedPin = "pin"
            override fun send(text: String): Boolean = error("Unexpected input")
            override fun cancel() = Unit
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AddressRecoverySessionTest {
    @Test fun retryCandidateThroughQuietProbeUntilTrustFailure() = runTest {
        val tv = Tv("room", "Room", "TV", "AA:BB:CC:DD:EE:FF", "192.168.1.5")
        val moved = "192.168.1.9"
        val peer = PairedPeer(tv)
        var scans = 0
        var status = ConnectionStatus.initial
        val session = RemoteSession(
            backgroundScope,
            peer,
            TvMessageLog(),
            { status = it },
            {},
            timing = SessionTiming(recoveryWindowMs = 5_000),
            rediscover = {
                scans++
                moved
            },
            saveAddress = { _, _ -> error("Unauthenticated address") },
            transport = peer
        )
        session.connect(tv)
        val live = peer.attempts.receive()
        live.message("""{"event":"ms.channel.connect","data":{"token":"new"}}""")
        runCurrent()
        peer.hosts.clear()
        live.closed()
        advanceTimeBy(1_001)
        assertEquals(0, scans)
        peer.attempts.receive().failed(ConnectionFailure.Transport)
        advanceTimeBy(2_001)
        peer.attempts.receive().closed()
        advanceTimeBy(33_000)
        runCurrent()
        assertEquals(ConnectionState.Unavailable, status.state)
        assertEquals(1, scans)
        assertEquals(tv.ip, peer.hosts.first())
        assertEquals(listOf(moved), peer.hosts.drop(1).distinct())
        assertEquals(3, peer.hosts.size)
        peer.attempts.receive().failed(ConnectionFailure.TrustChanged)
        advanceTimeBy(60_000)
        assertEquals(3, peer.hosts.size)
        assertEquals(ConnectionFailure.TrustChanged, status.failure)
        assertEquals(1, scans)
    }
}
