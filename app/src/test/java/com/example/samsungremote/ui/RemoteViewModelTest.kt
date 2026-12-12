package com.example.samsungremote.ui

import com.example.samsungremote.ir.DefaultIrRemoteController
import com.example.samsungremote.ir.FakeIrHardware
import com.example.samsungremote.network.DiscoveryResult
import com.example.samsungremote.network.FakeTvDiscovery
import com.example.samsungremote.network.FakeWifiTvRemote
import com.example.samsungremote.network.InMemoryTvConnectionStore
import com.example.samsungremote.network.TvAutoConnector
import com.example.samsungremote.network.TvConnectionState
import com.example.samsungremote.network.TvDeviceInfo
import com.example.samsungremote.network.WakeOnLan
import com.example.samsungremote.profile.BuiltInTvProfileRepository
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.protocol.IrProtocolRegistry
import com.example.samsungremote.remote.CommandRouter
import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteRepository
import com.example.samsungremote.remote.RemoteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val hardware = FakeIrHardware()
    private val wifi = FakeWifiTvRemote()
    private val discovery = FakeTvDiscovery()
    private val store = InMemoryTvConnectionStore()
    private val wakeOnLan = object : WakeOnLan() {
        override suspend fun wake(mac: String, host: String?) = true
    }
    private val tv = TvDeviceInfo("192.168.0.103", "uuid:tv", "Samsung Series (32)", null, "98:06:3C:42:AF:FE")

    private fun viewModel(profiles: BuiltInTvProfileRepository = BuiltInTvProfileRepository()): RemoteViewModel {
        val ir = RemoteRepository(profiles, IrProtocolRegistry(), DefaultIrRemoteController(hardware, dispatcher))
        return RemoteViewModel(
            repository = ir,
            router = CommandRouter(ir, wifi, store, wakeOnLan),
            wifiRemote = wifi,
            autoConnector = TvAutoConnector(wifi, discovery, store),
            savedTvName = { store.tvName },
        )
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    @Test
    fun `selects the Samsung profile by default`() {
        assertEquals("samsung", viewModel().uiState.value.selectedProfile?.id)
    }

    @Test
    fun `connects automatically to the TV on the phone's Wi-Fi at start`() = test {
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv))
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(TvConnectionState.Connected("192.168.0.103"), vm.uiState.value.wifi)
        assertEquals("Samsung Series (32)", vm.uiState.value.tvName)
        assertEquals(RemoteNotice.WifiConnected("Samsung Series (32)"), vm.uiState.value.notice)
    }

    @Test
    fun `buttons go over Wi-Fi once connected`() = test {
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv))
        val vm = viewModel()
        advanceUntilIdle()

        vm.onCommand(RemoteCommand.VOLUME_UP)
        advanceUntilIdle()

        assertEquals(listOf("KEY_VOLUP"), wifi.keysSent)
        assertTrue(hardware.transmitted.isEmpty())
        assertEquals(1, vm.uiState.value.sendCount)
    }

    @Test
    fun `without a TV on Wi-Fi, buttons still work over IR and failures stay quiet`() = test {
        val vm = viewModel()
        advanceUntilIdle()
        assertNull("background search failure isn't shown as an error", vm.uiState.value.error)

        vm.onCommand(RemoteCommand.POWER)
        advanceUntilIdle()
        assertEquals(1, hardware.transmitted.size)
        assertEquals(RemoteCommand.POWER, vm.uiState.value.lastSent)
    }

    @Test
    fun `several TVs open the chooser`() = test {
        val other = tv.copy(host = "192.168.0.50", id = "uuid:other", name = "Bedroom")
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv, other))
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(TvSearchState.Choose("192.168.0.x", listOf(tv, other)), vm.uiState.value.search)
        assertTrue(vm.uiState.value.connectionDialogVisible)

        vm.onChooseTv(other)
        advanceUntilIdle()
        assertEquals(TvConnectionState.Connected("192.168.0.50"), vm.uiState.value.wifi)
        assertFalse(vm.uiState.value.connectionDialogVisible)
    }

    @Test
    fun `search again reports when no TV is found`() = test {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onSearchAgain()
        advanceUntilIdle()
        assertEquals(RemoteError.NoTvFound("192.168.0.x"), vm.uiState.value.error)
    }

    @Test
    fun `phone without IR and without Wi-Fi explains why a button does nothing`() = test {
        hardware.hasEmitter = false
        val vm = viewModel()
        advanceUntilIdle()

        vm.onCommand(RemoteCommand.MUTE)
        advanceUntilIdle()
        assertEquals(RemoteError.WifiNotConnected, vm.uiState.value.error)
    }

    @Test
    fun `phone without IR wakes the remembered TV and reconnects once it has started`() = test {
        hardware.hasEmitter = false
        store.host = "192.168.0.103"
        store.tvName = "Samsung Series (32)"
        store.wifiMac = "98:06:3C:42:AF:FE"
        wifi.connectionState.value = TvConnectionState.Disconnected("192.168.0.103")
        wifi.connectResult = RemoteResult.Failure(RemoteError.ConnectionFailed("timeout")) // the TV is off
        val vm = viewModel()
        advanceUntilIdle()

        vm.onCommand(RemoteCommand.POWER)
        runCurrent()
        assertEquals(RemoteNotice.WakeSignalSent, vm.uiState.value.notice)
        assertTrue(vm.uiState.value.waking)

        wifi.connectResult = RemoteResult.Success // the TV has started
        advanceUntilIdle()
        assertEquals(TvConnectionState.Connected("192.168.0.103"), vm.uiState.value.wifi)
        assertFalse(vm.uiState.value.waking)
    }

    @Test
    fun `waking gives up quietly when the TV never comes back`() = test {
        hardware.hasEmitter = false
        store.host = "192.168.0.103"
        store.wifiMac = "98:06:3C:42:AF:FE"
        wifi.connectionState.value = TvConnectionState.Disconnected("192.168.0.103")
        wifi.connectResult = RemoteResult.Failure(RemoteError.ConnectionFailed("timeout"))
        val vm = viewModel()
        advanceUntilIdle()

        vm.onCommand(RemoteCommand.POWER)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.waking)
        assertFalse(vm.uiState.value.canSend)
    }

    @Test
    fun `phone volume keys control the TV only when the remote can reach it`() = test {
        hardware.hasEmitter = false
        val vm = viewModel()
        advanceUntilIdle()
        assertFalse("not connected: the phone keeps its own volume keys", vm.onVolumeKey(up = true))

        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv))
        vm.onSearchAgain()
        advanceUntilIdle()
        assertTrue(vm.onVolumeKey(up = true))
        assertTrue(vm.onVolumeKey(up = false))
        advanceUntilIdle()
        assertEquals(listOf("KEY_VOLUP", "KEY_VOLDOWN"), wifi.keysSent)
    }

    @Test
    fun `the play-pause key alternates between pause and play`() = test {
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv))
        val vm = viewModel()
        advanceUntilIdle()

        repeat(3) { vm.onPlayPause() }
        advanceUntilIdle()
        assertEquals(listOf("KEY_PAUSE", "KEY_PLAY", "KEY_PAUSE"), wifi.keysSent)
    }

    @Test
    fun `digits typed on the number keyboard go to the TV as number keys, and Enter is OK`() = test {
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv))
        val vm = viewModel()
        advanceUntilIdle()

        listOf("1", "0", ".", "5").forEach(vm::onKeyboardDigits) // "." is on number keyboards too
        vm.onKeyboardEnter()
        advanceUntilIdle()
        assertEquals(listOf("KEY_1", "KEY_0", "KEY_5", "KEY_ENTER"), wifi.keysSent)
    }

    @Test
    fun `forget TV`() = test {
        discovery.result = DiscoveryResult.Found("192.168.0.x", listOf(tv))
        val vm = viewModel()
        advanceUntilIdle()

        vm.onForgetTv()
        assertEquals(TvConnectionState.NotSetUp, vm.uiState.value.wifi)
        assertNull(vm.uiState.value.tvName)
        assertEquals(RemoteNotice.WifiForgotten, vm.uiState.value.notice)
    }

    @Test
    fun `no profiles at all is reported as a missing profile`() {
        val vm = viewModel(BuiltInTvProfileRepository(emptyList()))
        assertNull(vm.uiState.value.selectedProfile)
        assertEquals(RemoteError.ProfileNotFound(null), vm.uiState.value.error)
    }
}
