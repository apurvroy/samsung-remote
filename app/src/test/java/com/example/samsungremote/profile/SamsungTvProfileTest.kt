package com.example.samsungremote.profile

import com.example.samsungremote.profile.RemoteCommand.*
import com.example.samsungremote.profile.catalog.SamsungTvProfiles
import com.example.samsungremote.protocol.IrProtocolType
import com.example.samsungremote.protocol.Samsung32Protocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SamsungTvProfileTest {

    private val samsung = SamsungTvProfiles.samsungTv

    @Test
    fun `Samsung profile uses Samsung32 at 38 kHz`() {
        assertEquals(IrProtocolType.SAMSUNG32, samsung.protocol)
        assertEquals(38_000, samsung.carrierFrequencyHz)
    }

    @Test
    fun `Samsung profile maps every button on the remote`() {
        RemoteCommand.entries.forEach { assertNotNull("missing $it", samsung.codeFor(it)) }
    }

    @Test
    fun `Samsung codes match the published 32-bit codes`() {
        val published = mapOf(
            POWER to 0xE0E040BFL, VOLUME_UP to 0xE0E0E01FL, VOLUME_DOWN to 0xE0E0D02FL,
            MUTE to 0xE0E0F00FL, CHANNEL_UP to 0xE0E048B7L, CHANNEL_DOWN to 0xE0E008F7L,
            UP to 0xE0E006F9L, DOWN to 0xE0E08679L, LEFT to 0xE0E0A659L, RIGHT to 0xE0E046B9L,
            OK to 0xE0E016E9L, BACK to 0xE0E01AE5L, HOME to 0xE0E09E61L, MENU to 0xE0E058A7L,
            INPUT to 0xE0E0807FL,
            INFO to 0xE0E0F807L, GUIDE to 0xE0E0F20DL, EXIT to 0xE0E0B44BL, PREVIOUS_CHANNEL to 0xE0E0C837L,
            PLAY to 0xE0E0E21DL, PAUSE to 0xE0E052ADL, REWIND to 0xE0E0A25DL, FAST_FORWARD to 0xE0E012EDL,
            DIGIT_0 to 0xE0E08877L, DIGIT_1 to 0xE0E020DFL, DIGIT_2 to 0xE0E0A05FL,
            DIGIT_3 to 0xE0E0609FL, DIGIT_4 to 0xE0E010EFL, DIGIT_5 to 0xE0E0906FL,
            DIGIT_6 to 0xE0E050AFL, DIGIT_7 to 0xE0E030CFL, DIGIT_8 to 0xE0E0B04FL,
            DIGIT_9 to 0xE0E0708FL,
        )
        assertEquals(RemoteCommand.entries.size, published.size)
        published.forEach { (command, hex) ->
            assertEquals("$command", Samsung32Protocol.codeFromMsbFirstHex(hex), samsung.codeFor(command))
        }
    }

    @Test
    fun `Samsung is the built-in default profile`() {
        assertEquals(listOf(samsung), BuiltInTvProfileRepository().allProfiles())
    }
}
