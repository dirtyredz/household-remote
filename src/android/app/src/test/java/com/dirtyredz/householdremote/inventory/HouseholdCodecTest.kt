package com.dirtyredz.householdremote.inventory

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class HouseholdCodecTest {
    private val tv = Tv("living", "Living", "Test", "AA:BB:CC:DD:EE:FF", "192.168.1.5")

    @Test fun manifestsRejectSecretsAndPublicAddresses() {
        assertFalse(HouseholdImport.privateIp("8.8.8.8"))
        assertFalse(HouseholdImport.privateIp("192.168.1.300"))
        assertFalse(HouseholdImport.privateIp("010.1.2.3"))
        assertFalse(HouseholdImport.privateIp("+10.1.2.3"))
        assertThrows(Exception::class.java) {
            HouseholdImport.parse("""{"tvs":[],"token":"secret"}""")
        }
        assertThrows(Exception::class.java) {
            HouseholdImport.validate(tv.copy(ip = "evil.example"))
        }
    }
}
