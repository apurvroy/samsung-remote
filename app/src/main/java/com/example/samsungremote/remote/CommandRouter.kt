package com.example.samsungremote.remote

import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.network.TvConnectionStore
import com.example.samsungremote.network.TvPowerState
import com.example.samsungremote.network.WakeOnLan
import com.example.samsungremote.network.WifiTvRemote
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.TvProfile

/** How a button press reached the TV. */
enum class Transport { WIFI, IR, WAKE_ON_LAN }

sealed interface SendResult {
    data class Sent(val via: Set<Transport>) : SendResult
    data class Failed(val error: RemoteError) : SendResult
}

/**
 * Sends each button over Wi-Fi when the TV is connected, and over IR otherwise.
 *
 * Power is special: a TV that is fully off (or in standby) can't act on a Wi-Fi key press,
 * so turning it on uses IR (if the phone has it) plus a Wake-on-LAN packet.
 */
class CommandRouter(
    private val ir: RemoteRepository,
    private val wifi: WifiTvRemote,
    private val store: TvConnectionStore,
    private val wakeOnLan: WakeOnLan = WakeOnLan(),
) {
    suspend fun send(profile: TvProfile?, command: RemoteCommand): SendResult {
        profile ?: return SendResult.Failed(RemoteError.ProfileNotFound(null))
        val key = profile.wifiKeyFor(command)?.takeIf { wifi.platform == profile.platform }

        if (key != null && wifi.connectionState.value.isConnectedState()) {
            if (command == RemoteCommand.POWER && wifi.powerState() == TvPowerState.STANDBY) {
                return powerOn(profile, wifiKey = key)
            }
            if (wifi.sendKey(key) is RemoteResult.Success) return SendResult.Sent(setOf(Transport.WIFI))
            // Connection dropped mid-press: fall back below.
        }

        if (command == RemoteCommand.POWER && key != null) return powerOn(profile, wifiKey = null)

        if (ir.isIrSupported()) return ir.send(profile.id, command).toSendResult(Transport.IR)

        // No IR blaster: Wi-Fi is the only way. Reconnect if we know the TV.
        if (key == null) return SendResult.Failed(RemoteError.NoIrEmitter)
        if (wifi.connectionState.value is TvConnectionState.NotSetUp) return SendResult.Failed(RemoteError.WifiNotConnected)
        val connected = wifi.ensureConnected()
        if (connected is RemoteResult.Failure) return SendResult.Failed(connected.error)
        return wifi.sendKey(key).toSendResult(Transport.WIFI)
    }

    /**
     * Turns the TV on: IR if available, plus Wake-on-LAN when the TV's MAC address is known.
     *
     * Without IR, a TV in standby that still holds the Wi-Fi connection ([wifiKey] is set) also
     * gets the power key over Wi-Fi: many TVs keep listening in standby and wake up on it. The key
     * goes first, so the wake-up packet that follows finds the TV already turning on.
     */
    private suspend fun powerOn(profile: TvProfile, wifiKey: String?): SendResult {
        val via = mutableSetOf<Transport>()
        var irError: RemoteError? = null
        if (ir.isIrSupported()) {
            when (val result = ir.send(profile.id, RemoteCommand.POWER)) {
                RemoteResult.Success -> via += Transport.IR
                is RemoteResult.Failure -> irError = result.error
            }
        } else if (wifiKey != null && wifi.sendKey(wifiKey) is RemoteResult.Success) {
            via += Transport.WIFI
        }
        val mac = store.wifiMac
        if (mac != null && wakeOnLan.wake(mac, store.host)) via += Transport.WAKE_ON_LAN
        return if (via.isNotEmpty()) {
            SendResult.Sent(via)
        } else {
            SendResult.Failed(irError ?: RemoteError.WifiNotConnected)
        }
    }

    private fun TvConnectionState.isConnectedState() = this is TvConnectionState.Connected

    private fun RemoteResult.toSendResult(transport: Transport): SendResult = when (this) {
        RemoteResult.Success -> SendResult.Sent(setOf(transport))
        is RemoteResult.Failure -> SendResult.Failed(error)
    }
}
