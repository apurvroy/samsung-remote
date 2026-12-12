package com.example.samsungremote.network.samsung

import com.example.samsungremote.network.TvDeviceInfo
import com.example.samsungremote.network.TvPowerState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.net.URLEncoder
import kotlin.io.encoding.Base64

/**
 * Messages of the Samsung Tizen (2016+) local API: the remote-control WebSocket
 * `/api/v2/channels/samsung.remote.control` and the device-info endpoint `/api/v2/`.
 * Pure Kotlin so it can be unit-tested.
 */
object SamsungTvMessages {

    fun connectUrl(host: String, secure: Boolean, port: Int, clientName: String, token: String?): String {
        val scheme = if (secure) "wss" else "ws"
        val name = URLEncoder.encode(Base64.encode(clientName.toByteArray()), "UTF-8")
        val tokenParam = if (!token.isNullOrEmpty() && secure) "&token=${URLEncoder.encode(token, "UTF-8")}" else ""
        return "$scheme://$host:$port/api/v2/channels/samsung.remote.control?name=$name$tokenParam"
    }

    fun deviceInfoUrl(host: String, port: Int = 8001): String = "http://$host:$port/api/v2/"

    /** A single press of a remote key, e.g. `KEY_VOLUP`. */
    fun remoteKey(key: String): String = buildJsonObject {
        put("method", "ms.remote.control")
        putJsonObject("params") {
            put("Cmd", "Click")
            put("DataOfCmd", key)
            put("Option", "false")
            put("TypeOfRemote", "SendRemoteKey")
        }
    }.toString()

    /** Parses a message sent by the TV over the WebSocket. Unknown or malformed ones become [TvEvent.Other]. */
    fun parse(message: String): TvEvent {
        val root = runCatching { Json.parseToJsonElement(message).jsonObject }.getOrNull()
            ?: return TvEvent.Other(null)
        val event = root["event"]?.jsonPrimitive?.contentOrNull
        val data = root["data"] as? JsonObject
        return when (event) {
            "ms.channel.connect" -> TvEvent.Connected(token = data?.get("token")?.jsonPrimitive?.contentOrNull)
            "ms.channel.unauthorized", "ms.channel.timeOut" -> TvEvent.Unauthorized
            else -> TvEvent.Other(event)
        }
    }

    /** Parses the `/api/v2/` device description. Returns null for anything that isn't a Samsung TV. */
    fun parseDeviceInfo(host: String, body: String): TvDeviceInfo? {
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val device = root["device"] as? JsonObject ?: return null
        fun field(name: String) = device[name]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

        val isSamsungTv = field("type")?.contains("Samsung", ignoreCase = true) == true || field("OS") == "Tizen"
        if (!isSamsungTv) return null

        val rawName = field("name") ?: (root["name"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull ?: "Samsung TV"
        return TvDeviceInfo(
            host = host,
            id = field("id"),
            name = cleanName(rawName),
            model = field("modelName")?.takeIf { it != "0" } ?: field("model"),
            wifiMac = field("wifiMac"),
            powerState = when (field("PowerState")?.lowercase()) {
                "on" -> TvPowerState.ON
                "standby" -> TvPowerState.STANDBY
                else -> TvPowerState.UNKNOWN
            },
        )
    }

    /** "[TV] Samsung   Series (32)" → "Samsung Series (32)". */
    fun cleanName(name: String): String =
        name.removePrefix("[TV]").trim().replace(Regex("\\s+"), " ").ifEmpty { "Samsung TV" }
}

sealed interface TvEvent {
    data class Connected(val token: String?) : TvEvent
    data object Unauthorized : TvEvent
    data class Other(val event: String?) : TvEvent
}
