package com.dirtyredz.householdremote.network

import com.dirtyredz.householdremote.discovery.TvInfoClient
import java.net.InetSocketAddress
import java.net.ServerSocket
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class TvInfoPortTest {
    @Test fun onlyPrivateLanAddressesPass() {
        requirePrivateLan("192.168.1.20")
        TvInfoClient { error("Unexpected Wi-Fi lookup") }.use { info ->
            for (ip in listOf("127.0.0.1", "8.8.8.8", "tv.invalid")) {
                assertThrows(IllegalArgumentException::class.java) { requirePrivateLan(ip) }
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking { info.probe(ip) }
                }
            }
        }
    }

    @Test fun testSocketsAcceptOnlyTheExpectedDeviceAndPort() {
        ServerSocket(0, 1, loopbackAddress).use { peer ->
            val sockets = LoopbackSockets(peer.localPort, 8001)
            val unexpected = listOf(
                InetSocketAddress("10.77.66.3", 8001),
                InetSocketAddress(FAKE_TV_IP, 8002)
            )
            for (address in unexpected) {
                sockets.createSocket().use { socket ->
                    assertThrows(IllegalArgumentException::class.java) { socket.connect(address) }
                }
            }
            sockets.createSocket().use { socket ->
                socket.connect(InetSocketAddress(FAKE_TV_IP, 8001))
                assertEquals(peer.localSocketAddress, socket.remoteSocketAddress)
            }
        }
    }

    @Test fun httpCallsHaveOneBoundedAttempt() {
        val client = tvInfoHttpBuilder().build()
        try {
            assertEquals(3000, client.callTimeoutMillis)
            assertFalse(client.followRedirects)
            assertFalse(client.retryOnConnectionFailure)
        } finally {
            client.shutdown()
        }
    }
}
