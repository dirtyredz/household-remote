package com.dirtyredz.householdremote.inventory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HouseholdMergeTest {
    private val tv = Tv("living", "Living", "Test", "AA:BB:CC:DD:EE:FF", "192.168.1.5")

    @Test fun identitySurvivesIpDriftAndDeduplicates() {
        val household = Household(listOf(tv), tv.id)
        val merged = HouseholdRules.merge(
            household,
            tv.copy(id = "discovered", ip = "192.168.1.8")
        )
        assertEquals(1, merged.tvs.size)
        assertEquals("living", merged.tvs.single().id)
        assertEquals("192.168.1.8", merged.tvs.single().ip)
        assertThrows(IllegalArgumentException::class.java) {
            HouseholdRules.merge(household, tv.copy(mac = "11:22:33:44:55:66"))
        }
    }

    @Test fun fullInventoryAllowsOnlyUpdatesAndKeepsSelection() {
        val tvs = List(32) {
            tv.copy(id = "tv$it", mac = "AA:BB:CC:DD:EE:" + it.toString().padStart(2, '0'))
        }
        val current = Household(tvs, tvs.last().id)
        assertThrows(IllegalArgumentException::class.java) { HouseholdRules.merge(current, tv) }
        val found = tv.copy(name = "Discovery", model = "New", mac = tvs.last().mac.lowercase())
        val updated = HouseholdRules.merge(current, found.copy(ip = "10.0.0.5"))
        val expected = tvs.last().copy(model = "New", ip = "10.0.0.5")
        assertEquals(current.copy(tvs = tvs.dropLast(1) + expected), updated)
    }
}
