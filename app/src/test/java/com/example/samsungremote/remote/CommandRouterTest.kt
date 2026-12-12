package com.example.samsungremote.remote

import com.example.samsungremote.ir.DefaultIrRemoteController
import com.example.samsungremote.ir.FakeIrHardware
import com.example.samsungremote.network.FakeWifiTvRemote
import com.example.samsungremote.network.InMemoryTvConnectionStore
import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.network.TvPowerState
import com.example.samsungremote.network.WakeOnLan
import com.example.samsungremote.profile.BuiltInTvProfileRepository
import com.example.samsungremote.profile.IrCode
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.catalog.LgTvProfiles
import com.example.samsungremote.profile.catalog.SamsungTvProfiles
import com.example.samsungremote.protocol.IrProtocolRegistry
import com.example.samsungremote.protocol.Samsung32Protocol
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandRouterTest {

    private val dispatcher = StandardTestDispatcher()
    private val hardware = FakeIrHardware()
    private val samsung = SamsungTvProfiles.samsungTv
    private val ir = RemoteRepository(
        BuiltInTvProfileRepository(listOf(samsung, LgTvProfiles.lgNecTv)),
        IrProtocolRegistry(),
        DefaultIrRemoteController(hardware, dispatcher),
    )
    private val wifi = FakeWifiTvRemote()
    private val store = InMemoryTvConnectionStore()
    private val woken = mutableListOf<String>()
    private val wokenHosts = mutableListOf<String?>()
    private val wakeOnLan = object : WakeOnLan() {
        override suspend fun wake(mac: String, host: String?): Boolean {
            woken += mac
            wokenHosts += host
            return true
        }
    }
    private val router = CommandRouter(ir, wifi, store, wakeOnLan)

    private fun connected() {
        wifi.connectionState.value = TvConnectionState.Connected("tv")
    }

    @Test
    fun `buttons go over Wi-Fi when the TV is connected`() = runTest(dispatcher) {
        connected()

        assertEquals(SendResult.Sent(setOf(Transport.WIFI)), router.send(samsung, RemoteCommand.VOLUME_UP))
        assertEquals(SendResult.Sent(setOf(Transport.WIFI)), router.send(samsung, RemoteCommand.digit(7)))
        assertEquals(listOf("KEY_VOLUP", "KEY_7"), wifi.keysSent)
        assertTrue("IR not used", hardware.transmitted.isEmpty())
    }

    @Test
    fun `every Samsung button has a Wi-Fi key`() {
        RemoteCommand.entries.forEach { assertTrue("$it", samsung.wifiKeyFor(it) != null) }
    }

    @Test
    fun `buttons fall back to IR when Wi-Fi is down`() = runTest(dispatcher) {
        wifi.connectionState.value = TvConnectionState.Disconnected("tv")

        assertEquals(SendResult.Sent(setOf(Transport.IR)), router.send(samsung, RemoteCommand.MUTE))
        assertEquals(listOf(Samsung32Protocol.encode(IrCode(0x07, 0x0F))), hardware.transmitted)
    }

    @Test
    fun `power turns the TV off over Wi-Fi when it is on`() = runTest(dispatcher) {
        connected()
        assertEquals(SendResult.Sent(setOf(Transport.WIFI)), router.send(samsung, RemoteCommand.POWER))
        assertEquals(listOf("KEY_POWER"), wifi.keysSent)
    }

    @Test
    fun `power turns a standby TV on with IR and Wake-on-LAN`() = runTest(dispatcher) {
        connected()
        wifi.power = TvPowerState.STANDBY
        store.wifiMac = "98:06:3C:42:AF:FE"

        assertEquals(SendResult.Sent(setOf(Transport.IR, Transport.WAKE_ON_LAN)), router.send(samsung, RemoteCommand.POWER))
        assertTrue(wifi.keysSent.isEmpty())
        assertEquals(1, hardware.transmitted.size)
        assertEquals(listOf("98:06:3C:42:AF:FE"), woken)
    }

    @Test
    fun `without IR, a standby TV gets the power key over Wi-Fi and then Wake-on-LAN`() = runTest(dispatcher) {
        hardware.hasEmitter = false
        connected()
        wifi.power = TvPowerState.STANDBY
        store.host = "192.168.0.103"
        store.wifiMac = "98:06:3C:42:AF:FE"

        assertEquals(SendResult.Sent(setOf(Transport.WIFI, Transport.WAKE_ON_LAN)), router.send(samsung, RemoteCommand.POWER))
        assertEquals(listOf("KEY_POWER"), wifi.keysSent)
        assertEquals(listOf("98:06:3C:42:AF:FE"), woken)
        assertEquals("the TV's last address is a wake-up target", listOf<String?>("192.168.0.103"), wokenHosts)
    }

    @Test
    fun `without IR, a standby TV whose MAC is unknown still gets the power key`() = runTest(dispatcher) {
        hardware.hasEmitter = false
        connected()
        wifi.power = TvPowerState.STANDBY

        assertEquals(SendResult.Sent(setOf(Transport.WIFI)), router.send(samsung, RemoteCommand.POWER))
        assertEquals(listOf("KEY_POWER"), wifi.keysSent)
    }

    @Test
    fun `power without Wi-Fi and without IR sends only Wake-on-LAN`() = runTest(dispatcher) {
        hardware.hasEmitter = false
        store.wifiMac = "98:06:3C:42:AF:FE"
        wifi.connectionState.value = TvConnectionState.Disconnected("tv")

        assertEquals(SendResult.Sent(setOf(Transport.WAKE_ON_LAN)), router.send(samsung, RemoteCommand.POWER))
    }

    @Test
    fun `phone without IR reconnects Wi-Fi to send a button`() = runTest(dispatcher) {
        hardware.hasEmitter = false
        wifi.connectionState.value = TvConnectionState.Disconnected("tv")

        assertEquals(SendResult.Sent(setOf(Transport.WIFI)), router.send(samsung, RemoteCommand.HOME))
        assertEquals(listOf("tv"), wifi.connectCalls)
        assertEquals(listOf("KEY_HOME"), wifi.keysSent)
    }

    @Test
    fun `phone without IR and no TV set up`() = runTest(dispatcher) {
        hardware.hasEmitter = false
        assertEquals(SendResult.Failed(RemoteError.WifiNotConnected), router.send(samsung, RemoteCommand.HOME))
    }

    @Test
    fun `TV without Wi-Fi keys always uses IR`() = runTest(dispatcher) {
        connected()
        assertEquals(SendResult.Sent(setOf(Transport.IR)), router.send(LgTvProfiles.lgNecTv, RemoteCommand.VOLUME_UP))
        assertTrue(wifi.keysSent.isEmpty())
    }

    @Test
    fun `missing profile`() = runTest(dispatcher) {
        assertEquals(SendResult.Failed(RemoteError.ProfileNotFound(null)), router.send(null, RemoteCommand.OK))
    }
}
