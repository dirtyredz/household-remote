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

/** In-memory inventory that counts writes. */
class FakeHouseholds : HouseholdRepository {
    @Volatile var saves = 0
    override fun load() = Household()
    override fun save(household: Household) {
        saves++
    }
    override fun merge(current: Household, found: Iterable<Tv>) =
        current.copy(tvs = current.tvs + found)
}

/** A phone Wi-Fi the test turns on and off. */
class FakeWifiMonitor(private val initial: Boolean) : WifiMonitor {
    private var listener: (Boolean) -> Unit = {}
    override fun start(changed: (Boolean) -> Unit) {
        listener = changed
        changed(initial)
    }
    override fun stop() = Unit
    fun report(available: Boolean) = listener(available)
}

/** A started ViewModel with no saved pairing, so it never opens a remote session to a TV. */
fun startedModel(
    probe: TvProbe,
    discovery: SsdpDiscovery,
    wifi: WifiMonitor,
    households: HouseholdRepository = FakeHouseholds()
) = RemoteViewModel(
    repository = households,
    probe = probe,
    appProbe = object : AppInstallProbe {
        override suspend fun installed(ip: String) = emptyMap<TvApp, AppInstall>()
    },
    appLauncher = object : AppLauncher {
        override suspend fun launch(ip: String, app: TvApp) = false
    },
    discovery = discovery,
    wifi = wifi,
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
