package com.dirtyredz.householdremote.network

import org.junit.Assert.assertThrows
import org.junit.Test

class TvInfoPortTest {
    @Test fun onlyPrivateLanAddressesPassAndLoopbackOnlyWhenAllowed() {
        requirePrivateLan("192.168.1.20", allowLoopback = false)
        requirePrivateLan("127.0.0.1", allowLoopback = true)
        assertThrows(IllegalArgumentException::class.java) {
            requirePrivateLan("127.0.0.1", allowLoopback = false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            requirePrivateLan("8.8.8.8", allowLoopback = true)
        }
    }
}
