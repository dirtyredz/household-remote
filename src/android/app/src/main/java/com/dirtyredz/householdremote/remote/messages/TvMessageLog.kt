package com.dirtyredz.householdremote.remote.messages

import com.dirtyredz.householdremote.remote.SamsungProtocol
import com.dirtyredz.householdremote.remote.SamsungProtocol.KeyboardFrame
import com.dirtyredz.householdremote.remote.messages.LoggedMessage.Direction
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** App-session diagnostics. Only sanitized values enter the bounded in-memory history. */
class TvMessageLog(private val now: () -> String = { Instant.now().toString() }) {
    private val mutable = MutableStateFlow<List<LoggedMessage>>(emptyList())
    val entries = mutable.asStateFlow()
    private var redactor = MessageRedactor(emptyList())
    private var tvIdentity: String? = null
    private var wasUsable = false

    fun selectTv(tvIdentity: String, identities: List<String>) {
        redactor = MessageRedactor(identities)
        if (this.tvIdentity != tvIdentity) {
            this.tvIdentity = tvIdentity
            mutable.value = emptyList()
            wasUsable = false
        }
    }

    /** A session became usable; every one after this TV's first is marked as a reconnect. */
    fun usable() {
        if (wasUsable) append(LoggedMessage.Reconnected(now()))
        wasUsable = true
    }

    fun incoming(raw: String) = record(Direction.Incoming, raw)

    fun gridPress(raw: String, target: String) =
        record(Direction.Outgoing, raw, gridTarget = redactor.scrub(target))

    fun ignoredGridCharacter() = append(LoggedMessage.IgnoredGridCharacter(now()))

    fun outgoing(raw: String) {
        val frame = SamsungProtocol.keyboardFrame(raw) ?: return
        record(Direction.Outgoing, raw, keyboard = frame != KeyboardFrame.Digit)
    }

    private fun record(
        direction: Direction,
        raw: String,
        keyboard: Boolean = false,
        gridTarget: String? = null
    ) {
        val safe = redactor.redact(raw, keyboard)
        val decoded = if (keyboard) redactor.decodedText(safe) else null
        append(LoggedMessage.Frame(now(), direction, safe, decoded, gridTarget))
    }

    private fun append(message: LoggedMessage) {
        mutable.value = (mutable.value + message).takeLast(100)
    }
}
