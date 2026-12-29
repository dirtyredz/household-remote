package com.dirtyredz.householdremote.inventory

import com.dirtyredz.householdremote.network.PrivateLan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class HouseholdCodecTest {
    private val tv = Tv("living", "Living", "Test", "AA:BB:CC:DD:EE:FF", "192.168.1.5")

    @Test fun manifestsRejectSecretsAndPublicAddresses() {
        assertFalse(PrivateLan.privateIp("8.8.8.8"))
        assertFalse(PrivateLan.privateIp("192.168.1.300"))
        assertFalse(PrivateLan.privateIp("010.1.2.3"))
        assertFalse(PrivateLan.privateIp("+10.1.2.3"))
        assertThrows(Exception::class.java) {
            HouseholdCodec.decode("""{"tvs":[],"token":"secret"}""")
        }
        assertThrows(Exception::class.java) {
            HouseholdRules.validate(tv.copy(ip = "evil.example"))
        }
    }

    @Test fun strictRoundTripAndSizeLimit() {
        val household = Household(listOf(tv), tv.id)
        val text = HouseholdCodec.encode(household)
        val limit = text.padEnd(64 * 1024)
        assertEquals(household, HouseholdCodec.decode(limit))
        assertThrows(IllegalArgumentException::class.java) { HouseholdCodec.decode(limit + " ") }
        assertThrows(IllegalArgumentException::class.java) {
            HouseholdCodec.decode(text.dropLast(1) + ""","token":"secret"}""")
        }
    }

    @Test fun boundsAndIdentitiesAreCheckedAfterNormalization() {
        val tvs = List(33) {
            tv.copy(id = "tv$it", mac = "AA:BB:CC:DD:EE:" + it.toString().padStart(2, '0'))
        }
        val full = Household(tvs.take(32))
        assertEquals(full, HouseholdCodec.decode(HouseholdCodec.encode(full)))
        listOf(
            Household(),
            Household(tvs),
            Household(listOf(tv, tv.copy(mac = tvs.first().mac))),
            Household(listOf(tv, tv.copy(id = "other", mac = tv.mac.lowercase()))),
            Household(listOf(tv), "missing")
        ).forEach {
            val text = HouseholdCodec.encode(it)
            assertThrows(IllegalArgumentException::class.java) { HouseholdCodec.decode(text) }
        }
    }
}
