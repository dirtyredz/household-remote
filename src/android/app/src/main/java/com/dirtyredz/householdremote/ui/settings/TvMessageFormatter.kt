package com.dirtyredz.householdremote.ui.settings

import com.dirtyredz.householdremote.remote.messages.LoggedMessage
import com.dirtyredz.householdremote.remote.messages.LoggedMessage.Direction
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

internal object TvMessageFormatter {
    private val pretty = Json { prettyPrint = true }

    fun display(message: LoggedMessage): String = when (message) {
        is LoggedMessage.Reconnected -> "${message.time} — reconnected —"

        is LoggedMessage.IgnoredGridCharacter ->
            "${message.time} grid: unsupported character ignored"

        is LoggedMessage.Frame -> {
            val direction = when (message.direction) {
                Direction.Incoming -> "IN"

                Direction.Outgoing -> {
                    val target = message.gridTarget?.let { "; grid: $it" }.orEmpty()
                    "OUT (socket attempt$target)"
                }
            }
            val json = message.json?.let { pretty.encodeToString(JsonElement.serializer(), it) }
                ?: "[redacted non-JSON message]"
            val suffix = message.decodedText?.let { "\nDecoded text: $it" }.orEmpty()
            "${message.time} $direction\n$json$suffix"
        }
    }

    fun clipboard(lines: List<String>): String = lines.joinToString("\n\n")
}
