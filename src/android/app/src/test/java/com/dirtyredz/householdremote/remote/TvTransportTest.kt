package com.dirtyredz.householdremote.remote

import com.dirtyredz.householdremote.discovery.FakeWifi
import com.dirtyredz.householdremote.network.WifiRoute
import com.dirtyredz.householdremote.security.TvTrust
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The production transport as session tests use it: loopback stands in for Wi-Fi. */
fun loopbackTransport(timing: SessionTiming = SessionTiming()) =
    OkHttpTvTransport(timing.pingIntervalMs) { FakeWifi(SocketFactory.getDefault()) }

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
                object : TransportEvents {
                    override fun message(text: String) = Unit
                    override fun failed(failure: ConnectionFailure) {
                        failures.add(failure)
                    }
                    override fun closed() = Unit
                }
            )
            return failures.poll(5, TimeUnit.SECONDS).also {
                socket.cancel()
                assertEquals(requests, server.requestCount)
            }
        }
    }
}
