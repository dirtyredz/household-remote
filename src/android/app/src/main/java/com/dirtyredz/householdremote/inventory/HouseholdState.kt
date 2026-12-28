package com.dirtyredz.householdremote.inventory

class HouseholdState(private val repository: HouseholdRepository) {
    private var current = repository.load()
    val tvs get() = current.tvs
    val selected get() = tvs.find { it.id == current.selected }

    private fun save(next: Household) {
        current = next
        repository.save(current)
    }

    fun select(tv: Tv) = save(current.copy(selected = tv.id))

    fun merge(found: Iterable<Tv>) = save(repository.merge(current, found))

    fun add(tv: Tv) {
        val merged = repository.merge(current, listOf(tv))
        save(merged.copy(selected = merged.tvs.first { it.mac == tv.mac }.id))
    }

    fun saveAddress(tv: Tv) {
        val saved = checkNotNull(selected)
        check(saved.mac == tv.mac)
        merge(listOf(saved.copy(ip = tv.ip)))
    }
}
