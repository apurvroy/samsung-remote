package com.example.samsungremote.profile

import com.example.samsungremote.profile.RemoteCommand.*
import com.example.samsungremote.profile.catalog.LgTvProfiles
import com.example.samsungremote.protocol.IrProtocolType
import com.example.samsungremote.protocol.NecProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class TvProfileTest {

    private val lg = LgTvProfiles.lgNecTv

    @Test
    fun `LG profile uses NEC at 38 kHz`() {
        assertEquals(IrProtocolType.NEC, lg.protocol)
        assertEquals(38_000, lg.carrierFrequencyHz)
    }

    @Test
    fun `LG profile maps every button on the remote`() {
        RemoteCommand.entries.forEach { assertNotNull("missing $it", lg.codeFor(it)) }
    }

    @Test
    fun `LG codes match the published 32-bit NEC codes`() {
        val published = mapOf(
            POWER to 0x20DF10EFL, VOLUME_UP to 0x20DF40BFL, VOLUME_DOWN to 0x20DFC03FL,
            MUTE to 0x20DF906FL, CHANNEL_UP to 0x20DF00FFL, CHANNEL_DOWN to 0x20DF807FL,
            UP to 0x20DF02FDL, DOWN to 0x20DF827DL, LEFT to 0x20DFE01FL, RIGHT to 0x20DF609FL,
            OK to 0x20DF22DDL, BACK to 0x20DF14EBL, HOME to 0x20DF3EC1L, MENU to 0x20DFC23DL,
            INPUT to 0x20DFD02FL, DIGIT_0 to 0x20DF08F7L, DIGIT_1 to 0x20DF8877L,
            DIGIT_5 to 0x20DFA857L, DIGIT_9 to 0x20DF9867L,
            INFO to 0x20DF55AAL, GUIDE to 0x20DF956AL, EXIT to 0x20DFDA25L, PREVIOUS_CHANNEL to 0x20DF58A7L,
            PLAY to 0x20DF0DF2L, PAUSE to 0x20DF5DA2L, REWIND to 0x20DFF10EL, FAST_FORWARD to 0x20DF718EL,
        )
        published.forEach { (command, hex) ->
            assertEquals("$command", NecProtocol.codeFromMsbFirstHex(hex), lg.codeFor(command))
        }
    }

    @Test
    fun `digits map to consecutive commands`() {
        (0..9).forEach { n -> assertEquals(IrCode(0x04, 0x10 + n), lg.codeFor(RemoteCommand.digit(n))) }
    }

    @Test
    fun `digit helper rejects values outside 0-9`() {
        assertThrows(IllegalArgumentException::class.java) { RemoteCommand.digit(10) }
    }

    @Test
    fun `commands missing from a profile are unsupported`() {
        val minimal = lg.copy(id = "minimal", commands = mapOf(POWER to IrCode(1, 2)))
        assertNull(minimal.codeFor(MUTE))
    }

    @Test
    fun `display name includes the optional model`() {
        assertEquals("LG", lg.displayName)
        assertEquals("LG OLED55C1", lg.copy(model = "OLED55C1").displayName)
    }

    @Test
    fun `repository finds profiles by id`() {
        val repo = BuiltInTvProfileRepository(listOf(lg))
        assertEquals(lg, repo.profile("lg-nec"))
        assertNull(repo.profile("does-not-exist"))
    }

    @Test
    fun `repository rejects duplicate ids`() {
        assertThrows(IllegalArgumentException::class.java) { BuiltInTvProfileRepository(listOf(lg, lg)) }
    }
}
