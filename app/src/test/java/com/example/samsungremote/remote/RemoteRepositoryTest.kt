package com.example.samsungremote.remote

import com.example.samsungremote.ir.DefaultIrRemoteController
import com.example.samsungremote.ir.FakeIrHardware
import com.example.samsungremote.profile.BuiltInTvProfileRepository
import com.example.samsungremote.profile.IrCode
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.catalog.LgTvProfiles
import com.example.samsungremote.protocol.IrProtocolRegistry
import com.example.samsungremote.protocol.NecProtocol
import com.example.samsungremote.protocol.Samsung32Protocol
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteRepositoryTest {

    private val dispatcher = StandardTestDispatcher()
    private val hardware = FakeIrHardware()
    private val lg = LgTvProfiles.lgNecTv
    private val partial = lg.copy(id = "partial", commands = mapOf(RemoteCommand.POWER to IrCode(0x04, 0x08)))
    private val broken = lg.copy(id = "broken", commands = mapOf(RemoteCommand.POWER to IrCode(0x04, 0x1FF)))

    private fun repository(protocols: IrProtocolRegistry = IrProtocolRegistry()) = RemoteRepository(
        profiles = BuiltInTvProfileRepository(listOf(lg, partial, broken)),
        protocols = protocols,
        controller = DefaultIrRemoteController(hardware, dispatcher),
    )

    @Test
    fun `sends the NEC-encoded code for the pressed button`() = runTest(dispatcher) {
        val result = repository().send("lg-nec", RemoteCommand.VOLUME_UP)

        assertEquals(RemoteResult.Success, result)
        assertEquals(listOf(NecProtocol.encode(IrCode(0x04, 0x02), 38_000)), hardware.transmitted)
    }

    @Test
    fun `Samsung profile sends a Samsung32-encoded signal`() = runTest(dispatcher) {
        val repo = RemoteRepository(BuiltInTvProfileRepository(), IrProtocolRegistry(), DefaultIrRemoteController(hardware, dispatcher))

        assertEquals(RemoteResult.Success, repo.send("samsung", RemoteCommand.POWER))
        assertEquals(listOf(Samsung32Protocol.encode(IrCode(0x07, 0x02), 38_000)), hardware.transmitted)
    }

    @Test
    fun `unknown or missing profile id`() = runTest(dispatcher) {
        assertEquals(
            RemoteResult.Failure(RemoteError.ProfileNotFound("sony")),
            repository().send("sony", RemoteCommand.POWER),
        )
        assertEquals(
            RemoteResult.Failure(RemoteError.ProfileNotFound(null)),
            repository().send(null, RemoteCommand.POWER),
        )
        assertTrue(hardware.transmitted.isEmpty())
    }

    @Test
    fun `button not mapped in profile is unsupported`() = runTest(dispatcher) {
        assertEquals(
            RemoteResult.Failure(RemoteError.UnsupportedCommand(RemoteCommand.MUTE, "LG")),
            repository().send("partial", RemoteCommand.MUTE),
        )
        assertTrue(hardware.transmitted.isEmpty())
    }

    @Test
    fun `protocol without a registered encoder is unsupported`() = runTest(dispatcher) {
        val result = repository(IrProtocolRegistry(emptyList())).send("lg-nec", RemoteCommand.POWER)
        assertEquals(RemoteResult.Failure(RemoteError.UnsupportedProtocol("NEC")), result)
    }

    @Test
    fun `code that cannot be encoded is reported as invalid pattern`() = runTest(dispatcher) {
        val result = repository().send("broken", RemoteCommand.POWER)
        assertTrue((result as RemoteResult.Failure).error is RemoteError.InvalidPattern)
    }

    @Test
    fun `phone without IR blaster reports NoIrEmitter`() = runTest(dispatcher) {
        hardware.hasEmitter = false
        val repo = repository()

        assertEquals(false, repo.isIrSupported())
        assertEquals(RemoteResult.Failure(RemoteError.NoIrEmitter), repo.send("lg-nec", RemoteCommand.POWER))
    }
}
