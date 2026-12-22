package com.dirtyredz.householdremote.ui

import com.dirtyredz.householdremote.apps.AppInstall
import com.dirtyredz.householdremote.apps.AppInstallProbe
import com.dirtyredz.householdremote.apps.AppLauncher
import com.dirtyredz.householdremote.apps.TvApp
import com.dirtyredz.householdremote.discovery.SsdpDiscovery
import com.dirtyredz.householdremote.discovery.TvProbe
import com.dirtyredz.householdremote.inventory.Household
import com.dirtyredz.householdremote.inventory.HouseholdRepository
import com.dirtyredz.householdremote.inventory.Tv
import com.dirtyredz.householdremote.network.WifiMonitor
import com.dirtyredz.householdremote.power.AwakeClock
import com.dirtyredz.householdremote.power.PowerController
import com.dirtyredz.householdremote.power.TvWake
import com.dirtyredz.householdremote.remote.KeyDispatcher
import com.dirtyredz.householdremote.remote.RemoteSession
import com.dirtyredz.householdremote.security.Credential
import com.dirtyredz.householdremote.security.Credentials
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

    private fun offWifi() = RemoteViewModel(
        repository = object : HouseholdRepository {
            override fun load() = Household()
            override fun save(household: Household) = Unit
            override fun merge(current: Household, found: Iterable<Tv>) = current
        },
        probe = probe,
        appProbe = object : AppInstallProbe {
            override suspend fun installed(ip: String) = emptyMap<TvApp, AppInstall>()
        },
        appLauncher = object : AppLauncher {
            override suspend fun launch(ip: String, app: TvApp) = false
        },
        discovery = SsdpDiscovery(probe, {
            searches++
            throw IOException("no network")
        }, { error("no socket") }),
        wifi = object : WifiMonitor {
            override fun start(changed: (Boolean) -> Unit) = changed(false)
            override fun stop() = Unit
        },
        credentials = object : Credentials {
            override fun get(identity: String): Credential? = null
            override fun put(identity: String, credential: Credential) = Unit
            override fun remove(identity: String) = Unit
        },
        sessionFactory = { scope, credentials, status, cancelled, imeChanged ->
            RemoteSession(scope, credentials, status, cancelled, imeChanged = imeChanged)
        },
        dispatcherFactory = { scope, send, status, delayMs, gridAttempt ->
            KeyDispatcher(scope, send, status, gridDelayMs = delayMs, gridAttempt = gridAttempt)
        },
        powerFactory = { scope, link, changed ->
            PowerController(
                scope,
                link,
                object : TvWake {
                    override suspend fun wake(mac: String) = Unit
                },
                probe,
                object : AwakeClock {
                    override fun nowMillis() = 0L
                    override suspend fun waitMillis(duration: Long) = Unit
                },
                changed = changed
            )
        }
    ).also { it.start() }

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
