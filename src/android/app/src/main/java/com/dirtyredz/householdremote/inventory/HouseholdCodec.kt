package com.dirtyredz.householdremote.inventory

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal object HouseholdCodec {
    private val json = Json { ignoreUnknownKeys = false }

    fun decode(text: String): Household {
        require(text.length <= 64 * 1024) { "Manifest too large" }
        return HouseholdRules.validate(json.decodeFromString<Household>(text))
    }

    fun encode(household: Household): String = json.encodeToString(household)
}
