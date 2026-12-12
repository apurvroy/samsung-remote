package com.example.samsungremote.network.samsung

import com.example.samsungremote.network.InMemoryTvConnectionStore
import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteResult
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Runs the real OkHttp WebSocket client against a local fake TV.
 * Uses runBlocking (real time) because the client waits on real network I/O.
 */
class SamsungTvRemoteTest {

    private val server = MockWebServer()
    private val store = InMemoryTvConnectionStore()
    private val received = LinkedBlockingQueue<String>()
    private var tvSocket: WebSocket? = null

    @After
    fun tearDown() = server.shutdown()

    /** A fake TV that sends [onConnect] when a client connects and records what it receives. */
    private fun fakeTv(onConnect: String?) {
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                tvSocket = webSocket
                onConnect?.let { webSocket.send(it) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                received += text
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }
        }))
        server.start()
    }

    private fun remote() = SamsungTvRemote(
        store = store,
        endpoints = listOf(SamsungTvRemote.Endpoint(secure = false, port = server.port)),
        approvalTimeoutMs = 2_000,
    )

    private val host get() = server.hostName

    @Test
    fun `connects, saves the token and reports Connected`() = runBlocking {
        fakeTv("""{"event":"ms.channel.connect","data":{"token":"55555"}}""")
        val remote = remote()

        assertEquals(RemoteResult.Success, remote.connect(host))
        assertEquals(TvConnectionState.Connected(host), remote.connectionState.value)
        assertEquals(host, store.host)
        assertEquals("55555", store.token)
        val path = server.takeRequest().path!!
        assertTrue(path, path.startsWith("/api/v2/channels/samsung.remote.control?name=U2Ftc3VuZyBSZW1vdGU%3D"))
    }

    @Test
    fun `pressing Deny on the TV is reported as rejected`() = runBlocking {
        fakeTv("""{"event":"ms.channel.unauthorized"}""")
        val remote = remote()

        assertEquals(RemoteResult.Failure(RemoteError.ConnectionRejected), remote.connect(host))
        assertEquals(TvConnectionState.Failed(host, RemoteError.ConnectionRejected), remote.connectionState.value)
    }

    @Test
    fun `no answer to the Allow prompt times out as rejected`() = runBlocking {
        fakeTv(onConnect = null)
        val remote = remote()

        assertEquals(RemoteResult.Failure(RemoteError.ConnectionRejected), remote.connect(host))
    }

    @Test
    fun `unreachable TV is a connection failure`() = runBlocking {
        server.start()
        val port = server.port
        server.shutdown() // nothing listens on this port any more
        val remote = SamsungTvRemote(store, endpoints = listOf(SamsungTvRemote.Endpoint(false, port)))

        val result = remote.connect("127.0.0.1")
        assertTrue(result.toString(), (result as RemoteResult.Failure).error is RemoteError.ConnectionFailed)
    }

    @Test
    fun `sendKey sends a key press`() = runBlocking {
        fakeTv("""{"event":"ms.channel.connect","data":{}}""")
        val remote = remote()
        remote.connect(host)

        assertEquals(RemoteResult.Success, remote.sendKey("KEY_VOLUP"))
        assertEquals(SamsungTvMessages.remoteKey("KEY_VOLUP"), received.poll(2, TimeUnit.SECONDS))
    }

    @Test
    fun `a dropped connection is reported and keys are refused`() = runBlocking {
        fakeTv("""{"event":"ms.channel.connect","data":{}}""")
        val remote = remote()
        remote.connect(host)

        tvSocket!!.close(1000, "TV turned off")
        withTimeout(2_000) { remote.connectionState.first { it is TvConnectionState.Disconnected } }
        assertEquals(RemoteResult.Failure(RemoteError.WifiNotConnected), remote.sendKey("KEY_MUTE"))
    }

    @Test
    fun `forget clears the saved TV`() = runBlocking {
        fakeTv("""{"event":"ms.channel.connect","data":{"token":"1"}}""")
        val remote = remote()
        remote.connect(host)

        remote.forget()
        assertEquals(TvConnectionState.NotSetUp, remote.connectionState.value)
        assertEquals(null, store.host)
        assertEquals(null, store.token)
    }

    @Test
    fun `not set up means Wi-Fi is not connected`() = runBlocking {
        val remote = SamsungTvRemote(InMemoryTvConnectionStore())
        assertEquals(RemoteResult.Failure(RemoteError.WifiNotConnected), remote.ensureConnected())
        assertEquals(RemoteResult.Failure(RemoteError.WifiNotConnected), remote.sendKey("KEY_MUTE"))
    }
}
