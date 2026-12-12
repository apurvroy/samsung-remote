package com.example.samsungremote.remote

import com.example.samsungremote.ir.IrRemoteController
import com.example.samsungremote.profile.IrCode
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.TvProfile
import com.example.samsungremote.profile.TvProfileRepository
import com.example.samsungremote.protocol.IrEncodingException
import com.example.samsungremote.protocol.IrProtocolRegistry

/**
 * Turns "press VOLUME_UP on profile X" into an IR transmission:
 * profile lookup → command mapping → protocol encoding → [IrRemoteController].
 */
class RemoteRepository(
    private val profiles: TvProfileRepository,
    private val protocols: IrProtocolRegistry,
    private val controller: IrRemoteController,
) {
    fun isIrSupported(): Boolean = controller.isIrSupported()

    fun availableProfiles(): List<TvProfile> = profiles.allProfiles()

    fun profile(id: String): TvProfile? = profiles.profile(id)

    suspend fun send(profileId: String?, command: RemoteCommand): RemoteResult {
        val profile = profileId?.let(profiles::profile)
            ?: return RemoteResult.Failure(RemoteError.ProfileNotFound(profileId))

        val code = profile.codeFor(command)
            ?: return RemoteResult.Failure(RemoteError.UnsupportedCommand(command, profile.displayName))

        return transmit(profile, code)
    }

    private suspend fun transmit(profile: TvProfile, code: IrCode): RemoteResult {
        val protocol = protocols[profile.protocol]
            ?: return RemoteResult.Failure(RemoteError.UnsupportedProtocol(profile.protocol.name))

        val signal = try {
            protocol.encode(code, profile.carrierFrequencyHz)
        } catch (e: IrEncodingException) {
            return RemoteResult.Failure(RemoteError.InvalidPattern(e.message ?: "could not encode command"))
        }

        return controller.transmit(signal)
    }
}
