package com.dirtyredz.householdremote.discovery

import com.dirtyredz.householdremote.network.NoWifiException
import com.dirtyredz.householdremote.network.WifiRoute
import java.io.IOException
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException

data class SsdpReply(val ip: String, val text: String)

/** One M-SEARCH exchange: send the query, read replies until closed. */
interface SsdpSocket : AutoCloseable {
    fun send(payload: ByteArray)

    /** Next reply, or null when [timeoutMs] passes with none. */
    fun receive(timeoutMs: Int): SsdpReply?
}

/** An SSDP socket [step] failed. The message names the cause's class only, since its text can hold addresses. */
class SsdpException(step: String, cause: Exception) :
    IOException("Discovery failed at $step: ${cause.javaClass.simpleName}", cause)

private inline fun <T> step(name: String, block: () -> T): T = try {
    block()
} catch (error: Exception) {
    throw SsdpException(name, error)
}

/**
 * Socket pinned to the phone's Wi-Fi network, or [NoWifiException] without one. With mobile data active (or
 * a VPN) an unbound socket sends the multicast out the wrong interface, which looks exactly like "no TVs
 * found".
 */
class AndroidSsdpSocket(wifi: WifiRoute?) : SsdpSocket {
    private val socket = open(wifi ?: throw NoWifiException())

    private fun open(wifi: WifiRoute): MulticastSocket {
        val opened = step("socket") { MulticastSocket(null as InetSocketAddress?) }
        try {
            step("bind") {
                opened.reuseAddress = true
                wifi.bind(opened)
                opened.bind(InetSocketAddress(0))
            }
        } catch (error: SsdpException) {
            opened.close()
            throw error
        }
        try {
            opened.networkInterface = NetworkInterface.getByName(wifi.interfaceName)
        } catch (_: Exception) {
            // The Wi-Fi bind already routes it; the interface pin is best effort.
        }
        return opened
    }

    override fun send(payload: ByteArray) = step("send") {
        socket.send(DatagramPacket(payload, payload.size, InetAddress.getByName(GROUP), PORT))
    }

    override fun receive(timeoutMs: Int): SsdpReply? {
        val packet = DatagramPacket(ByteArray(8192), 8192)
        try {
            step("receive") {
                socket.soTimeout = timeoutMs
                socket.receive(packet)
            }
        } catch (error: SsdpException) {
            if (error.cause is SocketTimeoutException) return null
            throw error
        }
        val address = packet.address as? Inet4Address ?: return null
        return SsdpReply(address.hostAddress.orEmpty(), String(packet.data, 0, packet.length))
    }

    override fun close() = socket.close()

    companion object {
        const val GROUP = "239.255.255.250"
        const val PORT = 1900
    }
}
