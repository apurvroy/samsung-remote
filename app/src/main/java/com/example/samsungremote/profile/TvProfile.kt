package com.example.samsungremote.profile

import com.example.samsungremote.protocol.IrProtocolType

/** A protocol-level code: which device ([address]) and which function ([command]). */
data class IrCode(val address: Int, val command: Int)

/**
 * The TV's smart platform. It decides which non-IR features (app launch, text input) are
 * available and which network API implements them.
 */
enum class TvPlatform { GENERIC, SAMSUNG_TIZEN, LG_WEBOS }

/**
 * Everything needed to control one family of TVs.
 *
 * @property carrierFrequencyHz Overrides the protocol default when a brand uses a non-standard carrier.
 * @property commands Buttons this TV understands; any [RemoteCommand] missing here is "unsupported".
 * @property platform Smart-TV platform; decides which Wi-Fi API is used.
 * @property wifiKeys The same buttons as network key names (e.g. `KEY_VOLUP`), sent over Wi-Fi when
 *   the TV is connected. Buttons missing here always go over IR.
 */
data class TvProfile(
    val id: String,
    val manufacturer: String,
    val model: String? = null,
    val protocol: IrProtocolType,
    val carrierFrequencyHz: Int,
    val commands: Map<RemoteCommand, IrCode>,
    val platform: TvPlatform = TvPlatform.GENERIC,
    val wifiKeys: Map<RemoteCommand, String> = emptyMap(),
) {
    val displayName: String get() = if (model == null) manufacturer else "$manufacturer $model"

    fun codeFor(command: RemoteCommand): IrCode? = commands[command]

    fun wifiKeyFor(command: RemoteCommand): String? = wifiKeys[command]
}
