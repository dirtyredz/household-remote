package com.dirtyredz.householdremote.inventory

import kotlinx.serialization.Serializable

@Serializable
data class Tv(
    val id: String,
    val name: String,
    val model: String = "",
    val mac: String,
    val ip: String
)

@Serializable
data class Household(val tvs: List<Tv> = emptyList(), val selected: String? = null)
