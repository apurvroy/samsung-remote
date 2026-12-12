package com.example.samsungremote.remote

import com.example.samsungremote.ir.FrequencyRange
import com.example.samsungremote.profile.RemoteCommand

sealed interface RemoteResult {
    data object Success : RemoteResult
    data class Failure(val error: RemoteError) : RemoteResult
}

/** Every way an action can fail. The UI maps each case to a user-facing message. */
sealed interface RemoteError {
    // --- IR ---
    data object NoIrEmitter : RemoteError
    data class UnsupportedFrequency(val frequencyHz: Int, val supported: List<FrequencyRange>) : RemoteError
    data class InvalidPattern(val reason: String) : RemoteError
    data class TransmissionFailed(val reason: String?) : RemoteError
    data class ProfileNotFound(val profileId: String?) : RemoteError
    data class UnsupportedCommand(val command: RemoteCommand, val profileName: String) : RemoteError
    data class UnsupportedProtocol(val protocolName: String) : RemoteError

    // --- Wi-Fi (TV network API) ---
    /** Wi-Fi control is needed (e.g. this phone has no IR blaster) but the TV isn't connected. */
    data object WifiNotConnected : RemoteError
    /** This TV's platform has no Wi-Fi implementation (yet). */
    data class WifiUnsupported(val profileName: String) : RemoteError
    data class InvalidTvAddress(val input: String) : RemoteError
    data class ConnectionFailed(val reason: String?) : RemoteError
    /** The user pressed Deny on the TV's "allow this device" prompt, or it timed out. */
    data object ConnectionRejected : RemoteError

    data object NotOnWifi : RemoteError
    data class NoTvFound(val network: String) : RemoteError
    data class NoTvAtAddress(val host: String) : RemoteError
}
