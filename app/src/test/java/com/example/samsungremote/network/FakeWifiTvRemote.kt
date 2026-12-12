package com.example.samsungremote.network

import com.example.samsungremote.profile.TvPlatform
import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteResult
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [WifiTvRemote] that records what it was asked to do. */
class FakeWifiTvRemote(
    override val platform: TvPlatform = TvPlatform.SAMSUNG_TIZEN,
    initial: TvConnectionState = TvConnectionState.NotSetUp,
    var connectResult: RemoteResult = RemoteResult.Success,
    var power: TvPowerState = TvPowerState.ON,
) : WifiTvRemote {

    override val connectionState = MutableStateFlow(initial)

    val keysSent = mutableListOf<String>()
    val connectCalls = mutableListOf<String>()
    var forgetCalls = 0

    override suspend fun connect(host: String): RemoteResult {
        connectCalls += host
        connectionState.value = if (connectResult is RemoteResult.Success) {
            TvConnectionState.Connected(host)
        } else {
            TvConnectionState.Failed(host, (connectResult as RemoteResult.Failure).error)
        }
        return connectResult
    }

    override suspend fun ensureConnected(): RemoteResult = when (val state = connectionState.value) {
        is TvConnectionState.Connected -> RemoteResult.Success
        TvConnectionState.NotSetUp -> RemoteResult.Failure(RemoteError.WifiNotConnected)
        is TvConnectionState.Disconnected -> connect(state.host)
        is TvConnectionState.Failed -> connect(state.host)
        is TvConnectionState.Connecting -> connect(state.host)
        is TvConnectionState.WaitingForApproval -> connect(state.host)
    }

    override fun forget() {
        forgetCalls++
        connectionState.value = TvConnectionState.NotSetUp
    }

    override suspend fun sendKey(key: String): RemoteResult {
        if (connectionState.value !is TvConnectionState.Connected) return RemoteResult.Failure(RemoteError.WifiNotConnected)
        keysSent += key
        return RemoteResult.Success
    }

    override suspend fun powerState() = power
}
