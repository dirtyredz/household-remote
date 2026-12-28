package com.dirtyredz.householdremote.network

import android.net.ConnectivityManager
import java.io.IOException
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket
import javax.net.SocketFactory

/** The phone's Wi-Fi network as LAN sockets use it: everything opened through it leaves over Wi-Fi. */
interface WifiRoute {
    val interfaceName: String?
    val sockets: SocketFactory
    fun bind(socket: DatagramSocket)
}

/** The one wording for "no Wi-Fi", shared by LAN errors and the remote session's status. */
const val NO_WIFI_MESSAGE = "Phone not on Wi-Fi"

/** No network qualifies as the phone's Wi-Fi; LAN work fails with this instead of using another route. */
class NoWifiException : IOException(NO_WIFI_MESSAGE)

/** The route's sockets; without a route, a factory that fails each connect with [NoWifiException]. */
fun WifiRoute?.socketsOrNoWifi(): SocketFactory = this?.sockets ?: NoWifiSockets

private object NoWifiSockets : SocketFactory() {
    override fun createSocket(): Socket = throw NoWifiException()
    override fun createSocket(host: String, port: Int): Socket = throw NoWifiException()
    override fun createSocket(host: InetAddress, port: Int): Socket = throw NoWifiException()
    override fun createSocket(
        host: String,
        port: Int,
        localHost: InetAddress,
        localPort: Int
    ): Socket = throw NoWifiException()
    override fun createSocket(
        address: InetAddress,
        port: Int,
        localAddress: InetAddress,
        localPort: Int
    ): Socket = throw NoWifiException()
}

/** The current [phoneWifiNetwork] as a route, or null without one. Resolve it for each use. */
fun ConnectivityManager.phoneWifiRoute(): WifiRoute? = phoneWifiNetwork()?.let { network ->
    object : WifiRoute {
        override val interfaceName get() = getLinkProperties(network)?.interfaceName
        override val sockets get() = network.socketFactory
        override fun bind(socket: DatagramSocket) = network.bindSocket(socket)
    }
}
