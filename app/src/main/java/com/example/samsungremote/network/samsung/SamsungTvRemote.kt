package com.example.samsungremote.network.samsung

import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.network.TvConnectionStore
import com.example.samsungremote.network.TvDiscovery
import com.example.samsungremote.network.TvPowerState
import com.example.samsungremote.network.WifiTvRemote
import com.example.samsungremote.profile.TvPlatform
import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext

/**
 * [WifiTvRemote] for Samsung Tizen smart TVs (2016 and later), using the TV's remote-control
 * WebSocket.
 *
 * Newer TVs listen on `wss://…:8002` and hand out an access token once the user presses Allow
 * on the TV. Older ones only have `ws://…:8001`. Both are tried, in that order.
 */
class SamsungTvRemote(
    private val store: TvConnectionStore,
    private val deviceInfo: TvDiscovery? = null,
    /** How the TV lists this phone. Changing it makes paired TVs ask to Allow the phone again. */
    private val clientName: String = "Samsung Remote",
    private val endpoints: List<Endpoint> = listOf(Endpoint(secure = true, port = 8002), Endpoint(secure = false, port = 8001)),
    /** How long the TV's "Allow" prompt is given before we give up. */
    private val approvalTimeoutMs: Long = 30_000,
    httpClient: OkHttpClient? = null,
    /** Receives every message exchanged with the TV, with the access token removed. For debugging. */
    private val log: (String) -> Unit = {},
) : WifiTvRemote {

    data class Endpoint(val secure: Boolean, val port: Int)

    private val trustManager = PinningTrustManager(store)

    private val client: OkHttpClient = httpClient ?: OkHttpClient.Builder()
        .sslSocketFactory(
            SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }.socketFactory,
            trustManager,
        )
        // The TV's self-signed certificate never matches its IP; identity is checked by the pin instead.
        .hostnameVerifier { _, _ -> true }
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    override val platform = TvPlatform.SAMSUNG_TIZEN

    private val _connectionState = MutableStateFlow<TvConnectionState>(
        store.host?.let { TvConnectionState.Disconnected(it) } ?: TvConnectionState.NotSetUp
    )
    override val connectionState: StateFlow<TvConnectionState> = _connectionState.asStateFlow()

    private val connectLock = Mutex()

    @Volatile
    private var socket: WebSocket? = null

    private sealed interface Outcome {
        data object Connected : Outcome
        data object Rejected : Outcome
        data class Unreachable(val reason: String?) : Outcome
    }

    override suspend fun connect(host: String): RemoteResult = connectLock.withLock {
        closeSocket()
        store.host = host
        _connectionState.value = TvConnectionState.Connecting(host)

        var lastError: RemoteError = RemoteError.ConnectionFailed(null)
        for (endpoint in endpoints) {
            when (val outcome = attempt(host, endpoint)) {
                Outcome.Connected -> return@withLock RemoteResult.Success
                Outcome.Rejected -> {
                    lastError = RemoteError.ConnectionRejected
                    break
                }
                is Outcome.Unreachable -> lastError = RemoteError.ConnectionFailed(outcome.reason)
            }
        }
        _connectionState.value = TvConnectionState.Failed(host, lastError)
        RemoteResult.Failure(lastError)
    }

    private suspend fun attempt(host: String, endpoint: Endpoint): Outcome {
        val outcome = CompletableDeferred<Outcome>()
        val url = SamsungTvMessages.connectUrl(host, endpoint.secure, endpoint.port, clientName, store.token)

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                // Without a token the TV now shows its "Allow" prompt.
                if (store.token.isNullOrEmpty()) _connectionState.value = TvConnectionState.WaitingForApproval(host)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                log("<- " + text.replace(TOKEN_VALUE, "$1\"…\""))
                when (val event = SamsungTvMessages.parse(text)) {
                    is TvEvent.Connected -> {
                        // Old TVs don't use tokens; "" records that this TV already accepted us.
                        store.token = event.token ?: store.token ?: ""
                        if (endpoint.secure) trustManager.pendingPin?.let { store.certificatePin = it }
                        _connectionState.value = TvConnectionState.Connected(host)
                        outcome.complete(Outcome.Connected)
                    }
                    TvEvent.Unauthorized -> {
                        outcome.complete(Outcome.Rejected)
                        webSocket.close(NORMAL_CLOSURE, null)
                    }
                    is TvEvent.Other -> Unit
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(NORMAL_CLOSURE, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!outcome.complete(Outcome.Unreachable("closed by TV ($code)"))) onLost(webSocket, host)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!outcome.complete(Outcome.Unreachable(t.message))) onLost(webSocket, host)
            }
        }

        val webSocket = client.newWebSocket(Request.Builder().url(url).build(), listener)
        socket = webSocket
        // Socket-level failures arrive quickly (connect timeout); only the Allow prompt can take long.
        val result = withTimeoutOrNull(approvalTimeoutMs) { outcome.await() } ?: Outcome.Rejected
        if (result != Outcome.Connected) {
            webSocket.cancel()
            if (socket === webSocket) socket = null
        }
        return result
    }

    private fun onLost(webSocket: WebSocket, host: String) {
        if (socket !== webSocket) return
        socket = null
        _connectionState.value = TvConnectionState.Disconnected(host)
    }

    override suspend fun ensureConnected(): RemoteResult {
        if (socket != null && _connectionState.value is TvConnectionState.Connected) return RemoteResult.Success
        val host = store.host ?: return RemoteResult.Failure(RemoteError.WifiNotConnected)
        return connect(host)
    }

    override fun forget() {
        closeSocket()
        store.clear()
        _connectionState.value = TvConnectionState.NotSetUp
    }

    private fun closeSocket() {
        val old = socket
        socket = null
        old?.close(NORMAL_CLOSURE, null)
    }

    override suspend fun sendKey(key: String): RemoteResult {
        val webSocket = socket
        if (webSocket == null || _connectionState.value !is TvConnectionState.Connected) {
            return RemoteResult.Failure(RemoteError.WifiNotConnected)
        }
        log("-> key $key")
        return if (webSocket.send(SamsungTvMessages.remoteKey(key))) {
            RemoteResult.Success
        } else {
            RemoteResult.Failure(RemoteError.ConnectionFailed("connection to the TV was lost"))
        }
    }

    override suspend fun powerState(): TvPowerState {
        val host = store.host ?: return TvPowerState.UNKNOWN
        return deviceInfo?.deviceInfo(host)?.powerState ?: TvPowerState.UNKNOWN
    }

    private companion object {
        const val NORMAL_CLOSURE = 1000
        val TOKEN_VALUE = Regex("(\"token\"\\s*:\\s*)\"[^\"]*\"")
    }
}
