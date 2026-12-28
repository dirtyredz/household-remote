package com.dirtyredz.householdremote.discovery

import java.io.IOException
import java.net.SocketException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The production UDP and TCP sockets use the phone's Wi-Fi network or fail; they never fall back. */
class WifiSocketsTest {
    private val lan = FakeLan()

    @After fun closeLan() = lan.close()

    @Test fun ssdpSocketWithoutWifiFailsInsteadOfOpeningUnpinned() {
        val error = assertThrows(IOException::class.java) { ssdpSocket(null).close() }
        assertEquals("Phone not on Wi-Fi", error.message)
    }

    @Test fun ssdpSocketIsClosedWhenBindingToWifiFails() {
        lan.wifi.bindFailure = SocketException("injected")
        assertThrows(IOException::class.java) { ssdpSocket(lan.wifi).close() }
        assertTrue(checkNotNull(lan.wifi.bound).isClosed)
    }

    @Test fun cancellingAProbeEndsItsBlockedCall() = runBlocking {
        val ip = lan.tv(3, delayMs = 2_500)
        tvProbe { lan.wifi }.use { probe ->
            val start = System.nanoTime()
            assertEquals(null, withTimeoutOrNull(200) { probe.probe(ip) })
            val tookMs = (System.nanoTime() - start) / 1_000_000
            assertTrue("took $tookMs ms", tookMs < 1_500)
        }
    }

    @Test fun probeUsesTheWifiNetworkResolvedForEachCall() = runBlocking {
        val ip = lan.tv(2)
        FakeLan().use { other ->
            other.tv(2)
            var current: FakeWifi? = lan.wifi
            tvProbe { current }.use { probe ->
                assertEquals("AA:BB:CC:00:00:02", probe.probe(ip).mac)
                current = other.wifi
                probe.probe(ip)
                current = null
                val error = assertThrows(IOException::class.java) {
                    runBlocking { probe.probe(ip) }
                }
                assertEquals("Phone not on Wi-Fi", error.message)
            }
            assertEquals(listOf(ip), lan.dialled.toList())
            assertEquals(listOf(ip), other.dialled.toList())
        }
    }
}
