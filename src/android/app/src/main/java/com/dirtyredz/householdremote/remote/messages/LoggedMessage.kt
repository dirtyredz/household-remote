package com.dirtyredz.householdremote.remote.messages

import kotlinx.serialization.json.JsonElement

sealed interface LoggedMessage {
    val time: String

    enum class Direction { Incoming, Outgoing }

    data class Frame(
        override val time: String,
        val direction: Direction,
        val json: JsonElement?,
        val decodedText: String? = null,
        val gridTarget: String? = null
    ) : LoggedMessage

    data class Reconnected(override val time: String) : LoggedMessage

    data class IgnoredGridCharacter(override val time: String) : LoggedMessage
}
