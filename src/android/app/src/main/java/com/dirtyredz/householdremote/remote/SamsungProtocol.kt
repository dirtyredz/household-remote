package com.dirtyredz.householdremote.remote

import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

object SamsungProtocol {
    const val APPROVAL_MS = 90_000L

    /** The `action_type` values `ed.apps.launch` accepts. */
    const val DEEP_LINK = "DEEP_LINK"
    const val NATIVE_LAUNCH = "NATIVE_LAUNCH"
    val keys =
        setOf(
            "KEY_POWER", "KEY_HOME", "KEY_MENU", "KEY_SOURCE",
            "KEY_UP", "KEY_DOWN", "KEY_LEFT", "KEY_RIGHT", "KEY_ENTER",
            "KEY_RETURN", "KEY_EXIT", "KEY_VOLUP", "KEY_VOLDOWN", "KEY_MUTE",
            "KEY_CHUP", "KEY_CHDOWN", "KEY_INFO", "KEY_TOOLS"
        ) +
            (0..9).map { "KEY_$it" }
    fun url(ip: String, token: String): HttpUrl =
        "https://$ip:8002/api/v2/channels/samsung.remote.control"
            .toHttpUrl().newBuilder().addQueryParameter(
                "name",
                Base64.getEncoder().encodeToString("TV Tuneup".toByteArray())
            ).apply {
                if (token.isNotEmpty()) addQueryParameter("token", token)
            }.build()
    fun key(key: String): String {
        require(key in keys)
        return buildJsonObject {
            put("method", "ms.remote.control")
            put(
                "params",
                buildJsonObject {
                    put("Cmd", "Click")
                    put("DataOfCmd", key)
                    put("Option", "false")
                    put("TypeOfRemote", "SendRemoteKey")
                }
            )
        }.toString()
    }

    internal enum class KeyboardFrame { Snapshot, InputEnd, Digit }

    internal fun keyboardFrame(raw: String): KeyboardFrame? {
        val value = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
            ?: return null
        val params = value["params"] as? JsonObject ?: return null
        val command = (params["DataOfCmd"] as? JsonPrimitive)?.contentOrNull
        return when ((params["TypeOfRemote"] as? JsonPrimitive)?.contentOrNull) {
            "SendInputString" -> KeyboardFrame.Snapshot

            "SendInputEnd" -> KeyboardFrame.InputEnd

            "SendRemoteKey" -> if (command?.matches(Regex("KEY_[0-9]")) == true) {
                KeyboardFrame.Digit
            } else {
                null
            }

            else -> null
        }
    }

    /** Whole UTF-8 snapshot; replacement behavior needs attended TV acceptance. */
    fun text(text: String): String = buildJsonObject {
        put("method", "ms.remote.control")
        put(
            "params",
            buildJsonObject {
                put("Cmd", Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8)))
                put("DataOfCmd", "base64")
                put("TypeOfRemote", "SendInputString")
            }
        )
    }.toString()

    /** Remembered minimal completion shape; real-TV support remains unverified. */
    fun inputEnd(): String = buildJsonObject {
        put("method", "ms.remote.control")
        put("params", buildJsonObject { put("TypeOfRemote", "SendInputEnd") })
    }.toString()

    /**
     * Opens an installed app by its Tizen ID over the paired remote channel. The TV answers
     * with an `ed.apps.launch` event whose data is a bare status, not an object.
     */
    fun launch(appId: String, actionType: String): String {
        require(appId.isNotEmpty() && appId.all { it.isLetterOrDigit() || it == '.' })
        require(actionType == DEEP_LINK || actionType == NATIVE_LAUNCH)
        return buildJsonObject {
            put("method", "ms.channel.emit")
            put(
                "params",
                buildJsonObject {
                    put("event", "ed.apps.launch")
                    put("to", "host")
                    put(
                        "data",
                        buildJsonObject {
                            put("appId", appId)
                            put("action_type", actionType)
                        }
                    )
                }
            )
        }.toString()
    }

    /** The event name and, when `data` is an object carrying one, a refreshed token. */
    fun event(text: String): Pair<String?, String?> {
        val value = Json.parseToJsonElement(text).jsonObject
        val data = value["data"] as? JsonObject
        return (value["event"] as? JsonPrimitive)?.contentOrNull to
            (data?.get("token") as? JsonPrimitive)?.contentOrNull
    }
}
