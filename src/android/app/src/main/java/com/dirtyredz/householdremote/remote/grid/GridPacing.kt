package com.dirtyredz.householdremote.remote.grid

import android.content.Context

/** SharedPreferences file of the typing settings: grid delay here, layout choice in `ui/typing`. */
internal const val TYPING_PREFERENCES = "typing"

/** One definition of the user-configurable delay between app-grid key presses. */
object GridPacing {
    const val MIN_MS = 200L
    const val MAX_MS = 1_000L
    const val DEFAULT_MS = 400L
    const val STEP_MS = 50L

    fun coerce(delayMs: Long): Long = delayMs.coerceIn(MIN_MS, MAX_MS)
}

/** Owns the persisted grid-pacing setting and its key. */
class GridPacingSettings(context: Context) {
    private val preferences = context.getSharedPreferences(TYPING_PREFERENCES, Context.MODE_PRIVATE)

    fun load(): Long = GridPacing.coerce(preferences.getLong(KEY_DELAY_MS, GridPacing.DEFAULT_MS))

    fun save(delayMs: Long) {
        preferences.edit().putLong(KEY_DELAY_MS, GridPacing.coerce(delayMs)).apply()
    }

    private companion object {
        const val KEY_DELAY_MS = "gridDelayMs"
    }
}
