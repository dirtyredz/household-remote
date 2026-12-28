package com.dirtyredz.householdremote.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateLanTest {
    @Test fun acceptsBothEndsOfEachPrivateRange() {
        listOf(
            "10.0.0.0",
            "10.255.255.255",
            "172.16.0.0",
            "172.31.255.255",
            "192.168.0.0",
            "192.168.255.255"
        ).forEach { assertTrue(it, PrivateLan.privateIp(it)) }
    }

    @Test fun rejectsAdjacentRangesAndNoncanonicalInputs() {
        listOf(
            "9.255.255.255",
            "11.0.0.0",
            "172.15.255.255",
            "172.32.0.0",
            "192.167.255.255",
            "192.169.0.0",
            "127.0.0.1",
            "8.8.8.8",
            "localhost",
            "::1",
            "",
            "10.0.0",
            "10.0.0.1.2",
            "10..0.1",
            "10.0.0.256",
            "010.0.0.1",
            "10.0.00.1",
            "+10.0.0.1",
            "10.0.0.1 "
        ).forEach { assertFalse(it, PrivateLan.privateIp(it)) }
    }
}
