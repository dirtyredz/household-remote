package com.dirtyredz.householdremote.remote

import com.dirtyredz.householdremote.security.TvTrust
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Test

/** The production socket against a loopback TLS peer that refuses the upgrade. */
class TvTransportTest {
    @Test fun anUpgradeRefusedForAuthorizationIsDenied() {
        for (code in listOf(401, 403)) assertEquals(ConnectionFailure.Denied, refusedWith(code))
    }

    @Test fun anyOtherRefusedUpgradeIsATransportFailure() {
        assertEquals(ConnectionFailure.Transport, refusedWith(503))
    }

    private fun refusedWith(code: Int): ConnectionFailure? {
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
            val socket = OkHttpTvTransport(0).open(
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
            return failures.poll(5, TimeUnit.SECONDS).also { socket.cancel() }
        }
    }
}
