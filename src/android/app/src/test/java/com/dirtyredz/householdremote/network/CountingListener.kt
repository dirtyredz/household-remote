package com.dirtyredz.householdremote.network

import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** A loopback listener that counts each TCP connection and hangs up on it. */
internal class CountingListener : AutoCloseable {
    private val server = ServerSocket(0, 10, loopbackAddress)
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
