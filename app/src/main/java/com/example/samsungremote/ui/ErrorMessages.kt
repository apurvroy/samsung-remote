package com.example.samsungremote.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.samsungremote.R
import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.remote.RemoteError

@Composable
fun RemoteError.userMessage(): String = when (this) {
    RemoteError.NoIrEmitter -> stringResource(R.string.error_no_ir_emitter)
    is RemoteError.UnsupportedFrequency -> stringResource(
        R.string.error_unsupported_frequency,
        frequencyHz / 1000.0,
        supported.joinToString { "%.0f–%.0f kHz".format(it.minHz / 1000.0, it.maxHz / 1000.0) },
    )
    is RemoteError.InvalidPattern -> stringResource(R.string.error_invalid_pattern, reason)
    is RemoteError.TransmissionFailed ->
        stringResource(R.string.error_transmission_failed, reason ?: stringResource(R.string.error_unknown_reason))
    is RemoteError.ProfileNotFound -> stringResource(R.string.error_profile_not_found)
    is RemoteError.UnsupportedCommand ->
        stringResource(R.string.error_unsupported_command, command.label(), profileName)
    is RemoteError.UnsupportedProtocol -> stringResource(R.string.error_unsupported_protocol, protocolName)
    RemoteError.WifiNotConnected -> stringResource(R.string.error_wifi_not_connected)
    is RemoteError.WifiUnsupported -> stringResource(R.string.error_wifi_unsupported, profileName)
    is RemoteError.InvalidTvAddress -> stringResource(R.string.error_invalid_address, input)
    is RemoteError.ConnectionFailed ->
        stringResource(R.string.error_connection_failed, reason ?: stringResource(R.string.error_unknown_reason))
    RemoteError.ConnectionRejected -> stringResource(R.string.error_connection_rejected)
    RemoteError.NotOnWifi -> stringResource(R.string.error_not_on_wifi)
    is RemoteError.NoTvFound -> stringResource(R.string.error_no_tv_found, network)
    is RemoteError.NoTvAtAddress -> stringResource(R.string.error_no_tv_at_address, host)
}

/** Connection problems get a "Connect" snackbar action that opens the connection dialog. */
val RemoteError.offersConnection: Boolean
    get() = this == RemoteError.WifiNotConnected || this is RemoteError.ConnectionFailed ||
        this == RemoteError.ConnectionRejected || this is RemoteError.NoTvFound

@Composable
fun RemoteNotice.userMessage(): String = when (this) {
    is RemoteNotice.WifiConnected -> stringResource(R.string.notice_wifi_connected, tvName)
    RemoteNotice.WifiForgotten -> stringResource(R.string.notice_wifi_forgotten)
    RemoteNotice.WakeSignalSent -> stringResource(R.string.notice_wake_sent)
}

@Composable
fun TvConnectionState.label(): String = when (this) {
    TvConnectionState.NotSetUp -> stringResource(R.string.wifi_state_not_set_up)
    is TvConnectionState.Disconnected -> stringResource(R.string.wifi_state_disconnected)
    is TvConnectionState.Connecting -> stringResource(R.string.wifi_state_connecting)
    is TvConnectionState.WaitingForApproval -> stringResource(R.string.wifi_state_approval)
    is TvConnectionState.Connected -> stringResource(R.string.wifi_state_connected)
    is TvConnectionState.Failed -> stringResource(R.string.wifi_state_failed)
}
