package com.dirtyredz.householdremote.power

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WakePacketTest {
    @Test fun wakePacketIsSixFfAndSixteenMacs() {
        val bytes = WakePacket.bytes("AA:BB:CC:DD:EE:FF")
        assertEquals(102, bytes.size)
        assertTrue(bytes.take(6).all { it == 0xff.toByte() })
        repeat(16) {
            assertArrayEquals(
                byteArrayOf(
                    0xaa.toByte(),
                    0xbb.toByte(),
                    0xcc.toByte(),
                    0xdd.toByte(),
                    0xee.toByte(),
                    0xff.toByte()
                ),
                bytes.copyOfRange(6 + it * 6, 12 + it * 6)
            )
        }
    }
}
