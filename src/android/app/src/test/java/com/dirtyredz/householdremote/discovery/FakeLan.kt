package com.dirtyredz.householdremote.discovery

import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest

/**
 * Household devices on loopback for the production sockets. A device at 10.77.66.N answers SSDP from
 * 127.0.0.N; [wifi] hands out TCP sockets that reach [server] whatever private address was dialled, so a
 * probe finds a device only through the Wi-Fi network's socket factory.
 */
class FakeLan : AutoCloseable {
    private val loopback = InetAddress.getByName("127.0.0.1")
    private val announcements = linkedMapOf<String, String>()
    private val answers = mutableMapOf<String, MockResponse>()
    private val unreachable = mutableSetOf<String>()

    /** Private addresses dialled through the Wi-Fi socket factory. */
    val dialled = CopyOnWriteArrayList<String>()
    val server = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                answers.getValue(request.headers["Host"].orEmpty().substringBefore(':'))
        }
        start(loopback, 0)
    }
    val wifi = FakeWifi(RedirectingSockets())

    /** Runs after each query left the socket and the announcements were sent. */
    var afterSend: () -> Unit = {}
    var beforeSend: () -> Unit = {}

    fun announce(host: Int, text: String = SAMSUNG) = "10.77.66.$host".also {
        announcements[it] = text
    }

    fun tv(host: Int, code: Int = 200, delayMs: Long = 0) = announce(host).also {
        val mac = "AA:BB:CC:00:00:%02X".format(host)
        answers[it] = MockResponse.Builder().code(code)
            .headersDelay(delayMs, TimeUnit.MILLISECONDS)
            .body("""{"device":{"name":"TV $host","wifiMac":"$mac"}}""").build()
    }

    fun unreachableTv(host: Int) = announce(host).also { unreachable += it }

    /** The production socket; only the loopback sender address is translated to the device's. */
    fun openSocket(route: FakeWifi? = wifi): SsdpSocket {
        val real = ssdpSocket(route)
        return object : SsdpSocket by real {
            private var announced = false

            override fun send(payload: ByteArray) {
                beforeSend()
                real.send(payload)
                if (!announced) sendAnnouncements(checkNotNull(wifi.bound).localPort)
                announced = true
                afterSend()
            }

            override fun receive(timeoutMs: Int): SsdpReply? {
                val reply = real.receive(timeoutMs) ?: return null
                val device = "10.77.66." + reply.ip.substringAfterLast('.')
                // This PC's own SSDP service may answer the loopback query too.
                return reply.copy(ip = device).takeIf { device in announcements }
            }
        }
    }

    private fun sendAnnouncements(port: Int) = announcements.forEach { (device, text) ->
        val source = InetAddress.getByName("127.0.0." + device.substringAfterLast('.'))
        DatagramSocket(0, source).use {
            val bytes = text.toByteArray()
            it.send(DatagramPacket(bytes, bytes.size, loopback, port))
        }
    }

    override fun close() = server.close()

    private inner class RedirectingSockets : SocketFactory() {
        override fun createSocket(): Socket = object : Socket() {
            override fun connect(endpoint: SocketAddress, timeout: Int) {
                val device = (endpoint as InetSocketAddress).address.hostAddress.orEmpty()
                dialled += device
                if (device in unreachable) throw ConnectException("unreachable")
                super.connect(InetSocketAddress(loopback, server.port), timeout)
            }
        }
        override fun createSocket(host: String, port: Int) = unused()
        override fun createSocket(host: String, port: Int, from: InetAddress, fromPort: Int) =
            unused()
        override fun createSocket(host: InetAddress, port: Int) = unused()
        override fun createSocket(host: InetAddress, port: Int, from: InetAddress, fromPort: Int) =
            unused()
        private fun unused(): Socket = throw UnsupportedOperationException()
    }

    companion object {
        const val SAMSUNG = "HTTP/1.1 200 OK\r\nSERVER: Samsung-Linux/4.1 UPnP/1.0\r\n\r\n"
        const val ROUTER = "HTTP/1.1 200 OK\r\nSERVER: Linux UPnP router\r\n\r\n"
    }
}
