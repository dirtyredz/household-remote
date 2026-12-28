package com.dirtyredz.householdremote.discovery

import com.dirtyredz.householdremote.network.WifiRoute
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketException
import javax.net.SocketFactory

/*
 * How the discovery tests construct production sockets. Kept apart so the same tests can run against an older
 * commit with only this file replaced.
 */

/** The phone's Wi-Fi network, on this PC's loopback interface. */
class FakeWifi(override val sockets: SocketFactory) : WifiRoute {
    @Volatile var bindFailure: SocketException? = null

    @Volatile var bound: DatagramSocket? = null
        private set
    override val networkInterface: NetworkInterface =
        NetworkInterface.getByInetAddress(InetAddress.getByName("127.0.0.1"))

    override fun bind(socket: DatagramSocket) {
        bound = socket
        bindFailure?.let { throw it }
    }
}

fun ssdpSocket(wifi: FakeWifi?): SsdpSocket = AndroidSsdpSocket(wifi)

fun tvProbe(wifi: () -> FakeWifi?) = TvInfoClient(wifi)
