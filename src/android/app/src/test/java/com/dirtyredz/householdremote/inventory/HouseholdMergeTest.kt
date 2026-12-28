package com.dirtyredz.householdremote.inventory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HouseholdMergeTest {
    private val tv = Tv("living", "Living", "Test", "AA:BB:CC:DD:EE:FF", "192.168.1.5")

    @Test fun identitySurvivesIpDriftAndDeduplicates() {
        val household = Household(listOf(tv), tv.id)
        val merged = HouseholdImport.merge(
            household,
            tv.copy(id = "discovered", ip = "192.168.1.8")
        )
        assertEquals(1, merged.tvs.size)
        assertEquals("living", merged.tvs.single().id)
        assertEquals("192.168.1.8", merged.tvs.single().ip)
        assertThrows(IllegalArgumentException::class.java) {
            HouseholdImport.merge(household, tv.copy(mac = "11:22:33:44:55:66"))
        }
    }
}
