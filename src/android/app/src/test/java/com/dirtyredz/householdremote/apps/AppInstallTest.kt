package com.dirtyredz.householdremote.apps

import com.dirtyredz.householdremote.discovery.FakeWifi
import com.dirtyredz.householdremote.network.FAKE_TV_IP
import com.dirtyredz.householdremote.network.LoopbackSockets
import com.dirtyredz.householdremote.network.loopbackAddress
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Install status comes from a loopback fake TV only; nothing here contacts a real TV. */
class AppInstallTest {
    @Test fun httpStatusMapsToInstallState() {
        assertEquals(AppInstall.Installed, AppInstall.fromHttpStatus(200))
        assertEquals(AppInstall.NotInstalled, AppInstall.fromHttpStatus(404))
        listOf(204, 301, 401, 403, 500, 503).forEach {
            assertEquals("HTTP $it", AppInstall.Unknown, AppInstall.fromHttpStatus(it))
        }
    }

    @Test fun clientReadsEachAppWithOneGet() {
        MockWebServer().use { server ->
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val code = when (request.url.encodedPath) {
                        "/api/v2/applications/${TvApp.Netflix.appId}" -> 200
                        "/api/v2/applications/${TvApp.Prime.appId}" -> 404
                        "/api/v2/applications/${TvApp.Disney.appId}" -> 500
                        else -> 200
                    }
                    return MockResponse.Builder().code(code).body("{}").build()
                }
            }
            server.start(loopbackAddress, 0)
            val client = AppInstallClient { FakeWifi(LoopbackSockets(server.port, 8001)) }
            val found = runBlocking { client.installed(FAKE_TV_IP) }
            client.close()
            assertEquals(
                mapOf(
                    TvApp.Netflix to AppInstall.Installed,
                    TvApp.Prime to AppInstall.NotInstalled,
                    TvApp.Disney to AppInstall.Unknown,
                    TvApp.Jellyfin to AppInstall.Installed
                ),
                found
            )
            val requests = List(server.requestCount) { server.takeRequest() }
            assertTrue("read-only", requests.all { it.method == "GET" })
            assertEquals(TvApp.entries.size, requests.size)
            assertTrue(requests.all { it.headers["Host"] == "$FAKE_TV_IP:8001" })
            assertEquals(
                TvApp.entries.map { "/api/v2/applications/${it.appId}" }.toSet(),
                requests.map { it.url.encodedPath }.toSet()
            )
        }
    }

    @Test fun unreachableTvLeavesEveryButtonUsable() {
        val port = MockWebServer().run {
            start(loopbackAddress, 0)
            val free = this.port
            close()
            free
        }
        val client = AppInstallClient { FakeWifi(LoopbackSockets(port, 8001)) }
        val found = runBlocking { client.installed(FAKE_TV_IP) }
        client.close()
        assertEquals(TvApp.entries.associateWith { AppInstall.Unknown }, found)
    }

    @Test fun onlyPrivateLanAddressesAreProbed() {
        AppInstallClient { error("Unexpected Wi-Fi lookup") }.use { client ->
            for (ip in listOf("8.8.8.8", "127.0.0.1", "tv.invalid")) {
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking { client.installed(ip) }
                }
            }
        }
    }
}
