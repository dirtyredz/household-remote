package com.dirtyredz.householdremote.network

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.SocketAddress
import javax.net.SocketFactory

internal const val FAKE_TV_IP = "10.77.66.2"
internal val loopbackAddress: InetAddress = InetAddress.getByName("127.0.0.1")

internal fun noRequestClient() = tvInfoHttpBuilder()
    .addInterceptor { throw AssertionError("Unexpected HTTP request") }
    .build()

internal fun loopbackHttpClient(port: Int) = tvInfoHttpBuilder()
    .proxy(Proxy.NO_PROXY)
    .socketFactory(LoopbackSockets(port, 8001))
    .build()

internal class LoopbackSockets(
    peerPort: Int,
    private val expectedPort: Int,
    private val devices: Set<String> = setOf(FAKE_TV_IP),
    private val onDial: (String) -> Unit = {}
) : SocketFactory() {
    private val peer = InetSocketAddress(loopbackAddress, peerPort)

    override fun createSocket(): Socket = object : Socket(Proxy.NO_PROXY) {
        override fun connect(endpoint: SocketAddress, timeout: Int) {
            require(endpoint is InetSocketAddress && endpoint.port == expectedPort)
            val ip = requireNotNull(endpoint.address?.hostAddress)
            require(ip in devices && PrivateLan.privateIp(ip))
            onDial(ip)
            super.connect(peer, timeout)
        }
    }

    override fun createSocket(host: String, port: Int) = unused()
    override fun createSocket(host: String, port: Int, from: InetAddress, fromPort: Int) = unused()
    override fun createSocket(host: InetAddress, port: Int) = unused()
    override fun createSocket(host: InetAddress, port: Int, from: InetAddress, fromPort: Int) =
        unused()

    private fun unused(): Socket = throw UnsupportedOperationException()
}
