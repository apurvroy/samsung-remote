package com.example.samsungremote.network.samsung

import com.example.samsungremote.network.TvDeviceInfo
import com.example.samsungremote.network.TvPowerState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SamsungTvMessagesTest {

    @Test
    fun `connect url uses base64 client name and token only on the secure port`() {
        assertEquals(
            "wss://192.168.1.20:8002/api/v2/channels/samsung.remote.control?name=U2Ftc3VuZyBSZW1vdGU%3D&token=123",
            SamsungTvMessages.connectUrl("192.168.1.20", secure = true, port = 8002, clientName = "Samsung Remote", token = "123"),
        )
        assertEquals(
            "ws://192.168.1.20:8001/api/v2/channels/samsung.remote.control?name=U2Ftc3VuZyBSZW1vdGU%3D",
            SamsungTvMessages.connectUrl("192.168.1.20", secure = false, port = 8001, clientName = "Samsung Remote", token = "123"),
        )
    }

    @Test
    fun `remote key press message`() {
        val params = Json.parseToJsonElement(SamsungTvMessages.remoteKey("KEY_VOLUP")).jsonObject["params"]!!.jsonObject
        assertEquals("Click", params["Cmd"]!!.jsonPrimitive.content)
        assertEquals("KEY_VOLUP", params["DataOfCmd"]!!.jsonPrimitive.content)
        assertEquals("SendRemoteKey", params["TypeOfRemote"]!!.jsonPrimitive.content)
    }

    @Test
    fun `parses connect events with and without token`() {
        assertEquals(TvEvent.Connected("98765"), SamsungTvMessages.parse("""{"event":"ms.channel.connect","data":{"token":"98765"}}"""))
        assertEquals(TvEvent.Connected(null), SamsungTvMessages.parse("""{"event":"ms.channel.connect","data":{}}"""))
        assertEquals(TvEvent.Unauthorized, SamsungTvMessages.parse("""{"event":"ms.channel.unauthorized"}"""))
    }

    @Test
    fun `malformed messages are ignored`() {
        assertEquals(TvEvent.Other(null), SamsungTvMessages.parse("not json"))
        assertEquals(TvEvent.Other("ms.channel.clientConnect"), SamsungTvMessages.parse("""{"event":"ms.channel.clientConnect"}"""))
    }

    /** Trimmed from a real 2020 Samsung TV (model 20_KANTS2_FHD). */
    private val realDeviceInfo = """
        {"device":{"FrameTVSupport":"false","GamePadSupport":"true","ImeSyncedSupport":"true","Language":"en_GB",
        "OS":"Tizen","PowerState":"on","TokenAuthSupport":"true","VoiceSupport":"true","firmwareVersion":"Unknown",
        "id":"uuid:a1b2c3d4-0000-1111-2222-333344445555","model":"20_KANTS2_FHD","modelName":"0",
        "name":"[TV] Samsung   Series (32)","networkType":"wireless","type":"Samsung SmartTV",
        "wifiMac":"98:06:3C:42:AF:FE"},"id":"uuid:a1b2c3d4-0000-1111-2222-333344445555",
        "name":"[TV] Samsung   Series (32)","type":"Samsung SmartTV","version":"2.0.25"}
    """.trimIndent()

    @Test
    fun `parses a real device description`() {
        assertEquals(
            TvDeviceInfo(
                host = "192.168.0.103",
                id = "uuid:a1b2c3d4-0000-1111-2222-333344445555",
                name = "Samsung Series (32)",
                model = "20_KANTS2_FHD",
                wifiMac = "98:06:3C:42:AF:FE",
                powerState = TvPowerState.ON,
            ),
            SamsungTvMessages.parseDeviceInfo("192.168.0.103", realDeviceInfo),
        )
    }

    @Test
    fun `standby power state`() {
        val standby = realDeviceInfo.replace("\"PowerState\":\"on\"", "\"PowerState\":\"standby\"")
        assertEquals(TvPowerState.STANDBY, SamsungTvMessages.parseDeviceInfo("h", standby)!!.powerState)
    }

    @Test
    fun `other devices are not TVs`() {
        assertNull(SamsungTvMessages.parseDeviceInfo("h", """{"device":{"type":"Printer","name":"HP"}}"""))
        assertNull(SamsungTvMessages.parseDeviceInfo("h", "<html>router login</html>"))
    }

    @Test
    fun `cleans up TV names`() {
        assertEquals("Samsung Series (32)", SamsungTvMessages.cleanName("[TV] Samsung   Series (32)"))
        assertEquals("Samsung TV", SamsungTvMessages.cleanName("[TV]  "))
    }
}
