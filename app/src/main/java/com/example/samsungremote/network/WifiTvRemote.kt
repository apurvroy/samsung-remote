package com.example.samsungremote.network

import com.example.samsungremote.profile.TvPlatform
import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteResult
import kotlinx.coroutines.flow.StateFlow

/**
 * Remote control over the home Wi-Fi, using the TV's own network API.
 *
 * This is the main way buttons reach the TV. IR is the fallback: it's used when Wi-Fi isn't
 * connected, and to turn on a TV that is fully off (a TV that's off can't hear Wi-Fi).
 */
interface WifiTvRemote {
    /** The TV platform this implementation speaks to. */
    val platform: TvPlatform

    val connectionState: StateFlow<TvConnectionState>

    /** Connects to the TV at [host]. The first time, the user must press Allow on the TV. */
    suspend fun connect(host: String): RemoteResult

    /** Reconnects to the remembered TV if it's not already connected. */
    suspend fun ensureConnected(): RemoteResult

    /** Disconnects and forgets the TV, including its access token. */
    fun forget()

    /** Presses a remote key, e.g. `KEY_VOLUP`. */
    suspend fun sendKey(key: String): RemoteResult

    /** Whether the connected TV is on or in standby, if it reports it. */
    suspend fun powerState(): TvPowerState
}

enum class TvPowerState { ON, STANDBY, UNKNOWN }

sealed interface TvConnectionState {
    data object NotSetUp : TvConnectionState
    data class Disconnected(val host: String) : TvConnectionState
    data class Connecting(val host: String) : TvConnectionState
    /** Connected at the socket level; the TV is showing its "Allow this device?" prompt. */
    data class WaitingForApproval(val host: String) : TvConnectionState
    data class Connected(val host: String) : TvConnectionState
    data class Failed(val host: String, val error: RemoteError) : TvConnectionState
}

val TvConnectionState.isConnected: Boolean get() = this is TvConnectionState.Connected

/** Validates an IP address or hostname typed by the user. */
object TvAddress {
    private val ipv4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
    private val hostname = Regex("""^[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?(\.[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?)*$""")

    /** Returns the cleaned-up address, or null if it's neither an IPv4 address nor a hostname. */
    fun normalize(input: String): String? {
        val trimmed = input.trim()
        ipv4.matchEntire(trimmed)?.let { match ->
            return if (match.groupValues.drop(1).all { it.toInt() in 0..255 }) trimmed else null
        }
        // Anything made only of digits and dots that isn't a valid IPv4 address is a typo.
        if (trimmed.all { it.isDigit() || it == '.' }) return null
        return trimmed.takeIf { it.length <= 253 && hostname.matches(it) }
    }
}
