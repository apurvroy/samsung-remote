package com.example.samsungremote.network.samsung

import com.example.samsungremote.network.DiscoveryResult
import com.example.samsungremote.network.Ipv4Subnet
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SamsungLanDiscoveryTest {

    private val server = MockWebServer()

    @After
    fun tearDown() = server.shutdown()

    private val tvJson = """{"device":{"type":"Samsung SmartTV","OS":"Tizen","name":"[TV] Living Room",
        "id":"uuid:1","wifiMac":"AA:BB:CC:DD:EE:FF","PowerState":"on"}}"""

    @Test
    fun `finds a TV on the phone's network`() = runBlocking {
        server.enqueue(MockResponse().setBody(tvJson))
        server.start()
        // The fake phone is 127.0.0.2/30, so the only other host is 127.0.0.1, where the fake TV runs.
        val discovery = SamsungLanDiscovery({ Ipv4Subnet.parse("127.0.0.2", 30) }, infoPort = server.port)

        val result = discovery.discover() as DiscoveryResult.Found
        assertEquals(listOf("Living Room"), result.tvs.map { it.name })
        assertEquals("127.0.0.1", result.tvs.single().host)
        assertEquals("/api/v2/", server.takeRequest().path)
    }

    @Test
    fun `a TV outside the scanned range is found when it answers the SSDP search`() = runBlocking {
        server.enqueue(MockResponse().setBody(tvJson))
        server.start()
        // 127.0.0.2/31 has no other host to scan; the TV at 127.0.0.1 is only known through SSDP.
        val discovery = SamsungLanDiscovery(
            { Ipv4Subnet.parse("127.0.0.2", 31) },
            infoPort = server.port,
            ssdp = { setOf("127.0.0.1", "127.0.0.2") },
        )

        val result = discovery.discover() as DiscoveryResult.Found
        assertEquals(listOf("127.0.0.1"), result.tvs.map { it.host })
        assertEquals("the phone's own address isn't asked", 1, server.requestCount)
    }

    @Test
    fun `devices that aren't TVs are ignored`() = runBlocking {
        server.enqueue(MockResponse().setBody("<html>router</html>"))
        server.start()
        val discovery = SamsungLanDiscovery({ Ipv4Subnet.parse("127.0.0.2", 30) }, infoPort = server.port)

        assertEquals(emptyList<Any>(), (discovery.discover() as DiscoveryResult.Found).tvs)
    }

    @Test
    fun `not on Wi-Fi`() = runBlocking {
        assertEquals(DiscoveryResult.NotOnWifi, SamsungLanDiscovery({ null }).discover())
    }

    @Test
    fun `nothing listening is not a TV`() = runBlocking {
        server.start()
        val port = server.port
        server.shutdown()
        assertNull(SamsungLanDiscovery({ null }, infoPort = port).deviceInfo("127.0.0.1"))
    }
}
