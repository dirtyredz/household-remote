package com.dirtyredz.householdremote.ui

import android.app.Application
import android.net.ConnectivityManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dirtyredz.householdremote.apps.AppInstallClient
import com.dirtyredz.householdremote.apps.LegacyShortcuts
import com.dirtyredz.householdremote.apps.RestAppLauncher
import com.dirtyredz.householdremote.discovery.SsdpDiscovery
import com.dirtyredz.householdremote.discovery.TvInfoClient
import com.dirtyredz.householdremote.inventory.TvRepository
import com.dirtyredz.householdremote.network.AndroidWifiMonitor
import com.dirtyredz.householdremote.network.phoneWifiRoute
import com.dirtyredz.householdremote.power.MonotonicAwakeClock
import com.dirtyredz.householdremote.power.PowerController
import com.dirtyredz.householdremote.power.WakeOnLan
import com.dirtyredz.householdremote.remote.OkHttpTvTransport
import com.dirtyredz.householdremote.remote.RemoteSession
import com.dirtyredz.householdremote.remote.SessionTiming
import com.dirtyredz.householdremote.remote.grid.GridPacingSettings
import com.dirtyredz.householdremote.remote.input.KeyDispatcher
import com.dirtyredz.householdremote.remote.messages.TvMessageLog
import com.dirtyredz.householdremote.security.TokenStore
import com.dirtyredz.householdremote.ui.typing.TypingLayoutSettings

class RemoteViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass == RemoteViewModel::class.java)
        val connectivity = application.getSystemService(ConnectivityManager::class.java)
        val probe = TvInfoClient(connectivity::phoneWifiRoute)
        val discovery = SsdpDiscovery(application, probe, connectivity::phoneWifiRoute)
        val wake = WakeOnLan(connectivity::phoneWifiRoute)
        LegacyShortcuts.discard(application)
        val gridPacing = GridPacingSettings(application)
        val typingLayout = TypingLayoutSettings(application)
        return RemoteViewModel(
            initialGridDelayMs = gridPacing.load(),
            saveGridDelay = gridPacing::save,
            initialTypingLayout = typingLayout.load(),
            saveTypingLayout = typingLayout::save,
            repository = TvRepository(application),
            probe = probe,
            appProbe = AppInstallClient(connectivity::phoneWifiRoute),
            appLauncher = RestAppLauncher(connectivity::phoneWifiRoute),
            discovery = discovery,
            wifi = AndroidWifiMonitor(application),
            credentials = TokenStore(application),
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
                    transport = OkHttpTvTransport(
                        SessionTiming().pingIntervalMs,
                        connectivity::phoneWifiRoute
                    )
                )
            },
            dispatcherFactory = { scope, send, status, delayMs, gridAttempt ->
                KeyDispatcher(scope, send, status, gridDelayMs = delayMs, gridAttempt = gridAttempt)
            },
            powerFactory = { scope, link, changed ->
                PowerController(
                    scope,
                    link,
                    wake,
                    probe,
                    MonotonicAwakeClock,
                    changed = changed
                )
            }
        ) as T
    }
}
