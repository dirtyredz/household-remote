package com.dirtyredz.householdremote.inventory

import com.dirtyredz.householdremote.network.PrivateLan

internal object HouseholdRules {
    fun validate(tv: Tv): Tv {
        require(tv.id.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "Invalid TV ID" }
        require(tv.name.isNotBlank() && tv.name.length <= 80 && tv.model.length <= 100) {
            "Invalid TV name/model"
        }
        require(
            tv.mac.matches(Regex("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}")) &&
                tv.mac != "00:00:00:00:00:00"
        ) { "A valid TV MAC is required" }
        require(PrivateLan.privateIp(tv.ip)) { "Use a private LAN IPv4 address" }
        return tv.copy(mac = tv.mac.uppercase())
    }

    fun validate(value: Household): Household {
        require(value.tvs.size in 1..32) { "Import 1–32 TVs" }
        val tvs = value.tvs.map(::validate)
        require(
            tvs.distinctBy {
                it.id
            }.size == tvs.size && tvs.distinctBy {
                it.mac
            }.size == tvs.size
        ) { "Duplicate TV identity" }
        require(
            value.selected == null || tvs.any {
                it.id == value.selected
            }
        ) { "Unknown selection" }
        return value.copy(tvs = tvs)
    }

    fun merge(current: Household, found: Tv): Household {
        val tv = validate(found)
        if (current.tvs.any { it.mac == tv.mac }) {
            return current.copy(
                tvs = current.tvs.map {
                    if (it.mac == tv.mac) it.copy(ip = tv.ip, model = tv.model) else it
                }
            )
        }
        require(current.tvs.none { it.id == tv.id }) { "TV ID belongs to another MAC" }
        require(current.tvs.size < 32) { "Inventory full" }
        return current.copy(tvs = current.tvs + tv)
    }
}
