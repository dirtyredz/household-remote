package com.dirtyredz.householdremote.apps

import com.dirtyredz.householdremote.discovery.FakeWifi
import com.dirtyredz.householdremote.network.CountingListener
import com.dirtyredz.householdremote.network.FAKE_TV_IP
import com.dirtyredz.householdremote.network.LoopbackSockets
import com.dirtyredz.householdremote.network.WifiRoute
import com.dirtyredz.householdremote.network.loopbackAddress
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
            val defaultConnects = defaultNetworkConnects {
                AppInstallClient(wifi).use { client ->
                    val found = runBlocking { client.installed(FAKE_TV_IP) }
                    assertEquals(TvApp.entries.associateWith { AppInstall.Installed }, found)
                }
                RestAppLauncher(wifi).use { launcher ->
                    assertTrue(runBlocking { launcher.launch(FAKE_TV_IP, TvApp.Netflix) })
                }
            }
            assertEquals(0, defaultConnects)
            assertEquals(TvApp.entries.size + 1, lookups.get())
            assertEquals(TvApp.entries.size + 1, server.requestCount)
        }
    }

    @Test fun withoutAWifiRouteNoSocketIsConnected() {
        val defaultConnects = defaultNetworkConnects {
            AppInstallClient { null }.use { client ->
                val found = runBlocking { client.installed(FAKE_TV_IP) }
                assertEquals(TvApp.entries.associateWith { AppInstall.Unknown }, found)
            }
            RestAppLauncher { null }.use { launcher ->
                assertFalse(runBlocking { launcher.launch(FAKE_TV_IP, TvApp.Netflix) })
            }
        }
        assertEquals(0, defaultConnects)
    }

    @Test fun aLaunchCancelledDuringTheRouteLookupSendsNothing() {
        val received = requestsWhenCancelledInLookup(lookups = 1) { wifi ->
            RestAppLauncher(wifi).use { it.launch(FAKE_TV_IP, TvApp.Netflix) }
        }
        assertEquals(0, received)
    }

    @Test fun anInstallCheckCancelledDuringTheRouteLookupSendsNothing() {
        val received = requestsWhenCancelledInLookup(lookups = TvApp.entries.size) { wifi ->
            AppInstallClient(wifi).use { it.installed(FAKE_TV_IP) }
        }
        assertEquals(0, received)
    }

    /** Cancels [work] while all its [lookups] are resolving the route; returns what the TV received. */
    private fun requestsWhenCancelledInLookup(
        lookups: Int,
        work: suspend (() -> WifiRoute) -> Unit
    ): Int = MockWebServer().use { server ->
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                MockResponse.Builder().code(200).body("true").build()
        }
        server.start(loopbackAddress, 0)
        runBlocking {
            lateinit var job: Job
            val allResolving = CyclicBarrier(lookups) { job.cancel() }
            job = launch(start = CoroutineStart.LAZY) {
                work {
                    allResolving.await(5, TimeUnit.SECONDS)
                    FakeWifi(LoopbackSockets(server.port, 8001))
                }
            }
            job.join()
            assertTrue(job.isCancelled)
        }
        server.requestCount
    }

    /**
     * Counts the connects [block] attempts on the default network. A plain socket, as that network
     * makes, asks the system proxy selector before connecting; the Wi-Fi route's sockets never do.
     * The selector answers with a loopback SOCKS proxy, so no attempt leaves this PC.
     */
    private fun defaultNetworkConnects(block: () -> Unit): Int {
        val previous = ProxySelector.getDefault()
        val asked = AtomicInteger()
        CountingListener().use { proxy ->
            ProxySelector.setDefault(object : ProxySelector() {
                override fun select(uri: URI?): List<Proxy> {
                    asked.incrementAndGet()
                    return listOf(Proxy(Proxy.Type.SOCKS, proxy.address))
                }
                override fun connectFailed(uri: URI?, sa: SocketAddress?, e: IOException?) = Unit
            })
            try {
                block()
            } finally {
                ProxySelector.setDefault(previous)
            }
            return asked.get()
        }
    }
}
