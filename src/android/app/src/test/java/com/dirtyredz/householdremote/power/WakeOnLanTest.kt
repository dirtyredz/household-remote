package com.dirtyredz.householdremote.power

import com.dirtyredz.householdremote.discovery.FakeWifi
import java.net.InetAddress
import javax.net.SocketFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeOnLanTest {
    private val mac = "00:11:22:33:44:55"

    // Loopback stands in for the broadcast address, so no packet leaves this machine.
    private val loopback = InetAddress.getByName("127.0.0.1")

    @Test fun theWakeSocketIsBoundToTheWifiRoute() {
        val wifi = FakeWifi(SocketFactory.getDefault())
        val wake = WakeOnLan({ wifi }) { LanBroadcast(loopback, loopback) }

        runBlocking { wake.wake(mac) }

        assertTrue("socket bound through the route", wifi.bound?.isBound == true)
    }

    @Test fun withoutAWifiRouteNothingIsSent() {
        var lanLookups = 0
        val wake = WakeOnLan({ null }) {
            lanLookups++
            LanBroadcast(loopback, loopback)
        }

        val error = assertThrows(IllegalStateException::class.java) {
            runBlocking { wake.wake(mac) }
        }

        assertEquals("Connect to Wi-Fi first", error.message)
        assertEquals(0, lanLookups)
    }
}
