package com.example.samsungremote.network

import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvAutoConnectorTest {

    private val store = InMemoryTvConnectionStore()
    private val wifi = FakeWifiTvRemote()
    private val discovery = FakeTvDiscovery()
    private val connector = TvAutoConnector(wifi, discovery, store)

    private fun tv(host: String, id: String = "uuid:$host", mac: String? = null, name: String = "TV $host") =
        TvDeviceInfo(host = host, id = id, name = name, model = null, wifiMac = mac)

    @Test
    fun `first run connects to the only TV on the network`() = runTest {
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv("192.168.0.103", mac = "98:06:3C:42:AF:FE")))

        val result = connector.autoConnect()

        assertEquals(TvAutoConnector.Result.Connected(tv("192.168.0.103", mac = "98:06:3C:42:AF:FE")), result)
        assertEquals(listOf("192.168.0.103"), wifi.connectCalls)
        assertEquals("uuid:192.168.0.103", store.tvId)
        assertEquals("98:06:3C:42:AF:FE", store.wifiMac)
    }

    @Test
    fun `remembered address is tried first, without scanning`() = runTest {
        store.host = "192.168.0.103"
        store.tvId = "uuid:x"

        assertTrue(connector.autoConnect() is TvAutoConnector.Result.Connected)
        assertEquals(0, discovery.discoverCalls)
    }

    @Test
    fun `an older pairing learns the TV's id, name and MAC on reconnect`() = runTest {
        store.host = "192.168.0.103"
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv("192.168.0.103", mac = "98:06:3C:42:AF:FE", name = "Samsung Series (32)")))

        val result = connector.autoConnect() as TvAutoConnector.Result.Connected

        assertEquals("Samsung Series (32)", result.tv.name)
        assertEquals("uuid:192.168.0.103", store.tvId)
        assertEquals("98:06:3C:42:AF:FE", store.wifiMac)
    }

    @Test
    fun `remembered TV with a new IP address is found again without a fresh pairing`() = runTest {
        store.host = "192.168.0.103"
        store.tvId = "uuid:living-room"
        store.token = "123"
        wifi.connectResult = RemoteResult.Failure(RemoteError.ConnectionFailed("timeout"))
        discovery.result = DiscoveryResult.Found(
            "192.168.0.x",
            listOf(tv("192.168.0.50", id = "uuid:other"), tv("192.168.0.117", id = "uuid:living-room")),
        )

        wifi.connectResult = RemoteResult.Failure(RemoteError.ConnectionFailed("timeout"))
        connector.autoConnect()

        assertEquals(listOf("192.168.0.103", "192.168.0.117"), wifi.connectCalls)
        assertEquals(0, wifi.forgetCalls)
    }

    @Test
    fun `several unknown TVs means the user must choose`() = runTest {
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv("192.168.0.50"), tv("192.168.0.117")))

        val result = connector.autoConnect()

        assertEquals(TvAutoConnector.Result.ChooseTv("192.168.0.x", listOf(tv("192.168.0.50"), tv("192.168.0.117"))), result)
        assertTrue(wifi.connectCalls.isEmpty())
    }

    @Test
    fun `a single unknown TV is not joined if a different TV was remembered`() = runTest {
        store.tvId = "uuid:bedroom"
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv("192.168.0.50")))

        assertTrue(connector.autoConnect() is TvAutoConnector.Result.ChooseTv)
    }

    @Test
    fun `no TV and no Wi-Fi`() = runTest {
        assertEquals(TvAutoConnector.Result.Failed(RemoteError.NoTvFound("192.168.0.x")), connector.autoConnect())
        discovery.result = DiscoveryResult.NotOnWifi
        assertEquals(TvAutoConnector.Result.Failed(RemoteError.NotOnWifi), connector.autoConnect())
    }

    @Test
    fun `choosing a different TV drops the old pairing`() = runTest {
        store.tvId = "uuid:bedroom"
        connector.connectTo(tv("192.168.0.50"))
        assertEquals(1, wifi.forgetCalls)
        assertEquals("uuid:192.168.0.50", store.tvId)
    }

    @Test
    fun `typed address is checked for a TV first`() = runTest {
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv("192.168.0.103")))

        assertTrue(connector.connectToAddress(" 192.168.0.103 ") is TvAutoConnector.Result.Connected)
        assertEquals(TvAutoConnector.Result.Failed(RemoteError.NoTvAtAddress("192.168.0.9")), connector.connectToAddress("192.168.0.9"))
        assertEquals(TvAutoConnector.Result.Failed(RemoteError.InvalidTvAddress("192.168")), connector.connectToAddress("192.168"))
    }
}
