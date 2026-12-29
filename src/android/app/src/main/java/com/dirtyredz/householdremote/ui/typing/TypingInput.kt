package com.dirtyredz.householdremote.ui.typing

import com.dirtyredz.householdremote.remote.grid.GridTyping

/** Routes one keyboard generation according to whether this TV attempt opened its IME. */
internal class TypingInput(
    private val sendSnapshot: (String) -> Boolean,
    private val grid: GridTyping,
    private val discardGrid: () -> Unit = {},
    private var layout: TypingLayout = TypingLayout.Shared
) {
    private enum class Mode { Closed, Grid, TvIme }

    private var mode = Mode.Closed
    private var draft = ""

    init {
        grid.use(layout.keyboard)
    }

    fun onManualOpen(): Boolean {
        if (mode == Mode.Closed) {
            reset()
            grid.open()
            mode = Mode.Grid
        }
        return mode != Mode.Closed
    }

    /** Null means the layout ignores this event, including any pending input-end barrier. */
    fun onTvIme(active: Boolean): Boolean? {
        if (!layout.followsTvIme) return null
        if (!active) {
            reset()
        } else if (mode != Mode.TvIme) {
            discardGrid()
            grid.reset()
            mode = Mode.TvIme
        }
        return mode != Mode.Closed
    }

    fun useLayout(layout: TypingLayout) {
        reset()
        this.layout = layout
        grid.use(layout.keyboard)
    }

    fun reset() {
        discardGrid()
        grid.reset()
        draft = ""
        mode = Mode.Closed
    }

    fun changed(next: String): Boolean {
        val accepted = when (mode) {
            Mode.Closed -> return false
            Mode.Grid -> grid.edit(draft, next)
            Mode.TvIme -> sendSnapshot(next)
        }
        draft = next
        return accepted
    }
}
