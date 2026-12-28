package com.dirtyredz.householdremote.remote

import com.dirtyredz.householdremote.discovery.FakeWifi
import com.dirtyredz.householdremote.network.LoopbackSockets
import com.dirtyredz.householdremote.network.WifiRoute
import com.dirtyredz.householdremote.network.directSockets
import com.dirtyredz.householdremote.security.TvTrust
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.SocketFactory
import kotlin.concurrent.thread
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The production transport as session tests use it: loopback stands in for Wi-Fi. */
fun loopbackTransport(peerPort: Int, timing: SessionTiming = SessionTiming()) =
    OkHttpTvTransport(timing.pingIntervalMs) { FakeWifi(LoopbackSockets(peerPort, 8002)) }

/** The production socket against a loopback TLS peer that refuses the upgrade. */
class TvTransportTest {
    @Test fun anUpgradeRefusedForAuthorizationIsDenied() {
        for (code in listOf(401, 403)) assertEquals(ConnectionFailure.Denied, refusedWith(code))
    }

    @Test fun anyOtherRefusedUpgradeIsATransportFailure() {
        assertEquals(ConnectionFailure.Transport, refusedWith(503))
    }

    @Test fun theSocketIsOpenedThroughTheSuppliedRoute() {
        var opened = 0
        val counting = object : SocketFactory() {
            private val real = getDefault()
            override fun createSocket(): Socket = real.createSocket().also { opened++ }
            override fun createSocket(host: String, port: Int) = error("unused")
            override fun createSocket(host: InetAddress, port: Int) = error("unused")
            override fun createSocket(h: String, p: Int, l: InetAddress, lp: Int) = error("unused")
            override fun createSocket(h: InetAddress, p: Int, l: InetAddress, lp: Int) =
                error("unused")
        }

        assertEquals(ConnectionFailure.Denied, refusedWith(401, FakeWifi(counting)))
        assertTrue("opened $opened", opened > 0) // localhost may have two addresses
    }

    @Test fun withoutAWifiRouteNothingReachesThePeer() {
        assertEquals(ConnectionFailure.Transport, refusedWith(401, route = null, requests = 0))
    }

    @Test fun aSystemSocksProxyIsNeverDialled() {
        val route = FakeWifi(directSockets {}) // the production factory, minus the network pin
        assertEquals(1 to 0, connectionsUnderSocksProxy(route))
    }

    @Test fun withoutAWifiRouteASystemSocksProxyIsNotDialledEither() {
        assertEquals(0 to 0, connectionsUnderSocksProxy(route = null))
    }

    /** TCP connections accepted by the peer and by the default SOCKS proxy during one attempt. */
    private fun connectionsUnderSocksProxy(route: WifiRoute?): Pair<Int, Int> {
        val previous = ProxySelector.getDefault()
        CountingListener().use { peer ->
            CountingListener().use { proxy ->
                ProxySelector.setDefault(object : ProxySelector() {
                    override fun select(uri: URI?) = listOf(Proxy(Proxy.Type.SOCKS, proxy.address))
                    override fun connectFailed(uri: URI?, sa: SocketAddress?, e: IOException?) =
                        Unit
                })
                try {
                    val failures = LinkedBlockingQueue<ConnectionFailure>()
                    val socket = OkHttpTvTransport(0) { route }.open(
                        "https://127.0.0.1:${peer.address.port}/".toHttpUrl(),
                        "fake-pin",
                        false,
                        failureEvents(failures)
                    )
                    val failure = failures.poll(5, TimeUnit.SECONDS)
                    socket.cancel()
                    assertEquals(ConnectionFailure.Transport, failure)
                    return peer.accepted.get() to proxy.accepted.get()
                } finally {
                    ProxySelector.setDefault(previous)
                }
            }
        }
    }

    /** A loopback listener that counts each TCP connection and hangs up on it. */
    private class CountingListener : AutoCloseable {
        private val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val address = InetSocketAddress(server.inetAddress, server.localPort)
        val accepted = AtomicInteger()

        init {
            thread(isDaemon = true) {
                while (!server.isClosed) {
                    try {
                        server.accept().use { accepted.incrementAndGet() }
                    } catch (_: IOException) {
                        // Closed by the test.
                    }
                }
            }
        }

        override fun close() = server.close()
    }

    private fun failureEvents(failures: LinkedBlockingQueue<ConnectionFailure>) =
        object : TransportEvents {
            override fun message(text: String) = Unit
            override fun failed(failure: ConnectionFailure) {
                failures.add(failure)
            }
            override fun closed() = Unit
        }

    private fun refusedWith(
        code: Int,
        route: WifiRoute? = FakeWifi(SocketFactory.getDefault()),
        requests: Int = 1
    ): ConnectionFailure? {
        val certificate = HeldCertificate.Builder().commonName("Fake TV").build()
        val pin = TvTrust(null, true).apply {
            checkServerTrusted(arrayOf(certificate.certificate), "RSA")
        }.observed
        val failures = LinkedBlockingQueue<ConnectionFailure>()
        MockWebServer().use { server ->
            server.useHttps(
                HandshakeCertificates.Builder().heldCertificate(certificate).build()
                    .sslSocketFactory()
            )
            server.enqueue(MockResponse.Builder().code(code).build())
            server.start()
            val socket = OkHttpTvTransport(0) { route }.open(
                server.url("/"),
                pin,
                false,
                failureEvents(failures)
            )
            return failures.poll(5, TimeUnit.SECONDS).also {
                socket.cancel()
                assertEquals(requests, server.requestCount)
            }
        }
    }
}
