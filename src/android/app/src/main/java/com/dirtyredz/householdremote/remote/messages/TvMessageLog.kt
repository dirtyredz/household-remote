package com.dirtyredz.householdremote.remote.messages

import com.dirtyredz.householdremote.remote.SamsungProtocol
import com.dirtyredz.householdremote.remote.SamsungProtocol.KeyboardFrame
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** App-session diagnostics. Only sanitized values enter the bounded in-memory history. */
class TvMessageLog(private val now: () -> String = { Instant.now().toString() }) {
    private val mutable = MutableStateFlow<List<String>>(emptyList())
    val entries = mutable.asStateFlow()
    private var redactor = MessageRedactor(emptyList())
    private var tvIdentity: String? = null
    private var wasUsable = false
    private val pretty = Json { prettyPrint = true }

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
        if (wasUsable) {
            mutable.value = (mutable.value + "${now()} — reconnected —").takeLast(100)
        }
        wasUsable = true
    }

    fun incoming(raw: String) = record("IN", raw)

    fun gridPress(raw: String, target: String) =
        record("OUT (socket attempt; grid: ${redactor.scrub(target)})", raw)

    fun ignoredGridCharacter() {
        mutable.value =
            (mutable.value + "${now()} grid: unsupported character ignored").takeLast(100)
    }

    fun outgoing(raw: String) {
        val frame = SamsungProtocol.keyboardFrame(raw) ?: return
        record("OUT (socket attempt)", raw, keyboard = frame != KeyboardFrame.Digit)
    }

    private fun record(direction: String, raw: String, keyboard: Boolean = false) {
        val safe = redactor.redact(raw, keyboard)
        val rendered = safe?.let { pretty.encodeToString(JsonElement.serializer(), it) }
            ?: "[redacted non-JSON message]"
        val decoded = if (keyboard) redactor.decodedText(safe) else null
        val suffix = decoded?.let { "\nDecoded text: $it" }.orEmpty()
        mutable.value = (mutable.value + "${now()} $direction\n$rendered$suffix").takeLast(100)
    }
}
