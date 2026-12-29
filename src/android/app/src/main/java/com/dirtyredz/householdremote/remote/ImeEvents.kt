package com.dirtyredz.householdremote.remote

internal class ImeEvents(private val changed: (Boolean) -> Unit) {
    private var pendingStart = false

    fun received(event: String?, ready: Boolean) {
        when (event) {
            "ms.remote.imeStart" -> if (ready) changed(true) else pendingStart = true
            "ms.remote.imeEnd" -> reset()
        }
    }

    fun connected() {
        if (!pendingStart) return
        pendingStart = false
        changed(true)
    }

    fun reset() {
        pendingStart = false
        changed(false)
    }
}
