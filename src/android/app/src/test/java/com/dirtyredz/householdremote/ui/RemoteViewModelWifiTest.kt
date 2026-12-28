package com.dirtyredz.householdremote.ui

import com.dirtyredz.householdremote.discovery.SsdpDiscovery
import com.dirtyredz.householdremote.discovery.TvProbe
import com.dirtyredz.householdremote.inventory.Tv
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Finding TVs without Wi-Fi names the real cause and never touches the network. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemoteViewModelWifiTest {
    private var probes = 0
    private var searches = 0

    private val probe = object : TvProbe {
        override suspend fun probe(ip: String): Tv {
            probes++
            throw IOException("connect failed: ENETUNREACH")
        }
    }

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun offWifi() = startedModel(
        probe,
        SsdpDiscovery(probe, {
            searches++
            throw IOException("no network")
        }, { error("no socket") }),
        FakeWifiMonitor(false)
    )

    @Test fun discoverWithoutWifiSaysSoInsteadOfFindingNothing() = runTest {
        val model = offWifi()
        model.discover()
        assertEquals("Phone not on Wi-Fi", model.state.value.message)
        assertEquals(0, searches)
    }

    @Test fun addByIpWithoutWifiSaysSoInsteadOfASocketError() = runTest {
        val model = offWifi()
        model.add("192.168.1.20")
        assertEquals("Phone not on Wi-Fi", model.state.value.message)
        assertEquals(0, probes)
    }
}
