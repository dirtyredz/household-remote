package com.dirtyredz.householdremote.apps

import com.dirtyredz.householdremote.discovery.FakeWifi
import com.dirtyredz.householdremote.network.CountingListener
import com.dirtyredz.householdremote.network.FAKE_TV_IP
import com.dirtyredz.householdremote.network.LoopbackSockets
import com.dirtyredz.householdremote.network.loopbackAddress
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Both REST clients go out over the Wi-Fi route resolved for each call, directly, or not at all. */
class AppRouteTest {
    @Test fun everyRequestTakesAFreshWifiRouteAndNoSystemProxy() {
        MockWebServer().use { server ->
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest) =
                    MockResponse.Builder().code(200).body("true").build()
            }
            server.start(loopbackAddress, 0)
            val lookups = AtomicInteger()
            val wifi = {
                lookups.incrementAndGet()
                FakeWifi(LoopbackSockets(server.port, 8001))
            }
            val proxied = underHttpProxy {
                AppInstallClient(wifi).use { client ->
                    val found = runBlocking { client.installed(FAKE_TV_IP) }
                    assertEquals(TvApp.entries.associateWith { AppInstall.Installed }, found)
                }
                RestAppLauncher(wifi).use { launcher ->
                    assertTrue(runBlocking { launcher.launch(FAKE_TV_IP, TvApp.Netflix) })
                }
            }
            assertEquals(0, proxied)
            assertEquals(TvApp.entries.size + 1, lookups.get())
            assertEquals(TvApp.entries.size + 1, server.requestCount)
        }
    }

    @Test fun withoutAWifiRouteNothingIsSent() {
        val proxied = underHttpProxy {
            AppInstallClient { null }.use { client ->
                val found = runBlocking { client.installed(FAKE_TV_IP) }
                assertEquals(TvApp.entries.associateWith { AppInstall.Unknown }, found)
            }
            RestAppLauncher { null }.use { launcher ->
                assertFalse(runBlocking { launcher.launch(FAKE_TV_IP, TvApp.Netflix) })
            }
        }
        assertEquals(0, proxied)
    }

    /**
     * Runs [block] with a system HTTP proxy that only counts connections, and returns the count. A
     * client built inside it that used the default network would dial that proxy.
     */
    private fun underHttpProxy(block: () -> Unit): Int {
        val previous = ProxySelector.getDefault()
        CountingListener().use { proxy ->
            ProxySelector.setDefault(object : ProxySelector() {
                override fun select(uri: URI?) = listOf(Proxy(Proxy.Type.HTTP, proxy.address))
                override fun connectFailed(uri: URI?, sa: SocketAddress?, e: IOException?) = Unit
            })
            try {
                block()
            } finally {
                ProxySelector.setDefault(previous)
            }
            return proxy.accepted.get()
        }
    }
}
