package com.dirtyredz.householdremote.ui

import com.dirtyredz.householdremote.discovery.FakeLan
import com.dirtyredz.householdremote.discovery.FakeWifi
import com.dirtyredz.householdremote.discovery.MulticastLockHandle
import com.dirtyredz.householdremote.discovery.SsdpDiscovery
import com.dirtyredz.householdremote.discovery.tvProbe
import java.net.SocketException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

/**
 * What one Discover or Add tap says, through the production UDP socket, HTTP client and ViewModel
 * against [FakeLan]. Each failing stage must read differently (dk-46864487).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverStagesTest {
    private val lan = FakeLan()
    private val households = FakeHouseholds()
    private val monitor = FakeWifiMonitor(true)

    private val lock = object : MulticastLockHandle {
        override fun acquire() = Unit
        override fun release() = Unit
    }

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() {
        Dispatchers.resetMain()
        lan.close()
    }

    private fun model(windowMs: Long = 350, route: FakeWifi? = lan.wifi): RemoteViewModel {
        val probe = tvProbe { route }
        val discovery = SsdpDiscovery(probe, { lock }, { lan.openSocket(route) }, windowMs)
        return startedModel(probe, discovery, monitor, households)
    }

    private fun RemoteViewModel.result(): String = runBlocking {
        withTimeout(15_000) {
            state.first { it.message !in listOf("Discovering TVs…", "Add or discover a TV") }
        }.message
    }

    private fun discoverMessage(windowMs: Long = 350, route: FakeWifi? = lan.wifi): String {
        val model = model(windowMs, route)
        model.discover()
        return model.result()
    }

    @Test fun noUsableWifiNetwork() = assertEquals(
        "Phone not on Wi-Fi",
        discoverMessage(route = null)
    )

    @Test fun silence() =
        assertEquals("Found 0 TV(s): 0 replies, 0 Samsung, 0 verified", discoverMessage())

    @Test fun nonSamsungRepliesOnly() {
        lan.announce(9, FakeLan.ROUTER)
        assertEquals("Found 0 TV(s): 1 replies, 0 Samsung, 0 verified", discoverMessage())
    }

    @Test fun tvAnswersWithAnError() {
        lan.tv(2, code = 503)
        assertEquals(
            "Found 0 TV(s): 1 replies, 1 Samsung, 0 verified, 1 bad response",
            discoverMessage()
        )
    }

    @Test fun tvInformationTimesOut() {
        lan.tv(2, delayMs = 3_300)
        assertEquals(
            "Found 0 TV(s): 1 replies, 1 Samsung, 0 verified, 1 timeout",
            discoverMessage()
        )
    }

    @Test fun partialSuccessStillNamesTheFailure() {
        lan.unreachableTv(2)
        lan.tv(3)
        lan.announce(9, FakeLan.ROUTER)
        assertEquals(
            "Found 1 TV(s): 3 replies, 2 Samsung, 1 verified, 1 connect failure",
            discoverMessage()
        )
    }

    /** The production receive window; the elapsed time is reported for the validator. */
    @Test fun healthyPairIsListed() {
        lan.tv(2)
        lan.tv(3)
        val model = model(windowMs = 4_000)
        val start = System.nanoTime()
        model.discover()
        val message = model.result()
        println("healthy pair: ${(System.nanoTime() - start) / 1_000_000} ms")
        assertEquals("Found 2 TV(s): 2 replies, 2 Samsung, 2 verified", message)
        assertEquals(listOf("TV 2", "TV 3"), model.state.value.tvs.map { it.name })
    }

    @Test fun bindErrorNamesTheStep() {
        lan.wifi.bindFailure = SocketException("injected 192.168.1.2")
        assertEquals("Discovery failed at bind: SocketException", discoverMessage())
    }

    @Test fun sendErrorNamesTheStep() {
        lan.beforeSend = { checkNotNull(lan.wifi.bound).close() }
        assertEquals("Discovery failed at send: SocketException", discoverMessage())
    }

    @Test fun receiveErrorNamesTheStep() {
        lan.afterSend = { checkNotNull(lan.wifi.bound).close() }
        assertEquals("Discovery failed at receive: SocketException", discoverMessage())
    }

    @Test fun wifiLostDuringDiscoverSavesNothing() {
        lan.tv(2, delayMs = 400)
        val model = model()
        model.discover()
        loseWifiDuringProbe()
        assertEquals("Phone not on Wi-Fi", model.result())
        assertEquals(0, households.saves)
    }

    @Test fun wifiLostDuringAddSavesNothing() {
        val ip = lan.tv(2, delayMs = 400)
        val model = model()
        model.add(ip)
        loseWifiDuringProbe()
        assertEquals("Phone not on Wi-Fi", model.result())
        assertEquals(0, households.saves)
    }

    @Test fun wifiLostDuringAddReplacesTheProbeError() {
        val ip = lan.tv(2, code = 503, delayMs = 400)
        val model = model()
        model.add(ip)
        loseWifiDuringProbe()
        assertEquals("Phone not on Wi-Fi", model.result())
    }

    private fun loseWifiDuringProbe() {
        assertNotNull(lan.server.takeRequest(5, TimeUnit.SECONDS))
        monitor.report(false)
    }
}
