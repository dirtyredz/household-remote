package com.dirtyredz.householdremote.ui

import com.dirtyredz.householdremote.apps.AppInstall
import com.dirtyredz.householdremote.apps.AppInstallProbe
import com.dirtyredz.householdremote.apps.AppLauncher
import com.dirtyredz.householdremote.apps.TvApp
import com.dirtyredz.householdremote.discovery.SsdpDiscovery
import com.dirtyredz.householdremote.discovery.TvProbe
import com.dirtyredz.householdremote.inventory.Household
import com.dirtyredz.householdremote.inventory.HouseholdRepository
import com.dirtyredz.householdremote.inventory.HouseholdRules
import com.dirtyredz.householdremote.inventory.Tv
import com.dirtyredz.householdremote.network.WifiMonitor
import com.dirtyredz.householdremote.power.AwakeClock
import com.dirtyredz.householdremote.power.PowerController
import com.dirtyredz.householdremote.power.TvWake
import com.dirtyredz.householdremote.remote.RemoteSession
import com.dirtyredz.householdremote.remote.TvTransport
import com.dirtyredz.householdremote.remote.input.KeyDispatcher
import com.dirtyredz.householdremote.remote.messages.TvMessageLog
import com.dirtyredz.householdremote.security.Credential
import com.dirtyredz.householdremote.security.Credentials
import com.dirtyredz.householdremote.ui.typing.TypingLayout

/** In-memory inventory that counts writes. */
class FakeHouseholds(private var saved: Household = Household()) : HouseholdRepository {
    @Volatile var saves = 0
    override fun load() = saved
    override fun save(household: Household) {
        saved = household
        saves++
    }
    override fun merge(current: Household, found: Iterable<Tv>) =
        found.fold(current, HouseholdRules::merge)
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

/** A started ViewModel with fake transport and no saved pairing by default. */
fun startedModel(
    probe: TvProbe,
    discovery: SsdpDiscovery,
    wifi: WifiMonitor,
    households: HouseholdRepository = FakeHouseholds(),
    credentials: Credentials = object : Credentials {
        override fun get(identity: String) = null
        override fun put(identity: String, credential: Credential) = Unit
        override fun remove(identity: String) = Unit
    },
    transport: TvTransport = TvTransport { _, _, _, _ -> error("Unexpected socket") },
    initialTypingLayout: TypingLayout = TypingLayout.Shared,
    checkApps: (String) -> Unit = {}
) = RemoteViewModel(
    repository = households,
    initialTypingLayout = initialTypingLayout,
    probe = probe,
    appProbe = object : AppInstallProbe {
        override suspend fun installed(ip: String): Map<TvApp, AppInstall> {
            checkApps(ip)
            return emptyMap()
        }
    },
    appLauncher = object : AppLauncher {
        override suspend fun launch(ip: String, app: TvApp) = false
    },
    discovery = discovery,
    wifi = wifi,
    credentials = credentials,
    messages = TvMessageLog(),
    sessionFactory = { scope, store, log, status, cancelled, imeChanged, saveAddress ->
        RemoteSession(
            scope,
            store,
            log,
            status,
            cancelled,
            imeChanged = imeChanged,
            rediscover = discovery::replacementIp,
            saveAddress = saveAddress,
            transport = transport
        )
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
