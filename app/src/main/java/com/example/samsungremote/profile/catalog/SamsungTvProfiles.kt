package com.example.samsungremote.profile.catalog

import com.example.samsungremote.profile.IrCode
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.RemoteCommand.*
import com.example.samsungremote.profile.TvPlatform
import com.example.samsungremote.profile.TvProfile
import com.example.samsungremote.protocol.IrProtocolType
import com.example.samsungremote.protocol.Samsung32Protocol

/**
 * Samsung TVs (LED/QLED/Neo QLED/The Frame, including Tizen smart TVs) use Samsung32 with address 0x07.
 * Tizen smart TVs also accept the same buttons over Wi-Fi as named keys ([TvProfile.wifiKeys]).
 *
 * The comments show each code in the MSB-first hex form used by LIRC / IRremote dumps,
 * e.g. power = 0xE0E040BF. [Samsung32Protocol.codeFromMsbFirstHex] converts between the two.
 */
object SamsungTvProfiles {

    private const val SAMSUNG_ADDRESS = 0x07

    private fun samsung(command: Int) = IrCode(SAMSUNG_ADDRESS, command)

    val samsungTv = TvProfile(
        id = "samsung",
        manufacturer = "Samsung",
        model = null,
        platform = TvPlatform.SAMSUNG_TIZEN,
        protocol = IrProtocolType.SAMSUNG32,
        carrierFrequencyHz = Samsung32Protocol.CARRIER_FREQUENCY_HZ,
        commands = mapOf(
            POWER to samsung(0x02),        // E0E040BF
            VOLUME_UP to samsung(0x07),    // E0E0E01F
            VOLUME_DOWN to samsung(0x0B),  // E0E0D02F
            MUTE to samsung(0x0F),         // E0E0F00F
            CHANNEL_UP to samsung(0x12),   // E0E048B7
            CHANNEL_DOWN to samsung(0x10), // E0E008F7
            UP to samsung(0x60),           // E0E006F9
            DOWN to samsung(0x61),         // E0E08679
            LEFT to samsung(0x65),         // E0E0A659
            RIGHT to samsung(0x62),        // E0E046B9
            OK to samsung(0x68),           // E0E016E9 (Enter)
            BACK to samsung(0x58),         // E0E01AE5 (Return)
            HOME to samsung(0x79),         // E0E09E61 (Smart Hub)
            MENU to samsung(0x1A),         // E0E058A7
            INPUT to samsung(0x01),        // E0E0807F (Source)
            INFO to samsung(0x1F),         // E0E0F807
            GUIDE to samsung(0x4F),        // E0E0F20D
            EXIT to samsung(0x2D),         // E0E0B44B
            PREVIOUS_CHANNEL to samsung(0x13), // E0E0C837 (Pre-Ch)
            PLAY to samsung(0x47),         // E0E0E21D
            PAUSE to samsung(0x4A),        // E0E052AD
            REWIND to samsung(0x45),       // E0E0A25D
            FAST_FORWARD to samsung(0x48), // E0E012ED
            // Samsung's digit codes are not consecutive.
            DIGIT_0 to samsung(0x11),      // E0E08877
            DIGIT_1 to samsung(0x04),      // E0E020DF
            DIGIT_2 to samsung(0x05),      // E0E0A05F
            DIGIT_3 to samsung(0x06),      // E0E0609F
            DIGIT_4 to samsung(0x08),      // E0E010EF
            DIGIT_5 to samsung(0x09),      // E0E0906F
            DIGIT_6 to samsung(0x0A),      // E0E050AF
            DIGIT_7 to samsung(0x0C),      // E0E030CF
            DIGIT_8 to samsung(0x0D),      // E0E0B04F
            DIGIT_9 to samsung(0x0E),      // E0E0708F
        ),
        wifiKeys = mapOf(
            POWER to "KEY_POWER",
            VOLUME_UP to "KEY_VOLUP",
            VOLUME_DOWN to "KEY_VOLDOWN",
            MUTE to "KEY_MUTE",
            CHANNEL_UP to "KEY_CHUP",
            CHANNEL_DOWN to "KEY_CHDOWN",
            UP to "KEY_UP",
            DOWN to "KEY_DOWN",
            LEFT to "KEY_LEFT",
            RIGHT to "KEY_RIGHT",
            OK to "KEY_ENTER",
            BACK to "KEY_RETURN",
            HOME to "KEY_HOME",
            MENU to "KEY_MENU",
            INPUT to "KEY_SOURCE",
            INFO to "KEY_INFO",
            GUIDE to "KEY_GUIDE",
            EXIT to "KEY_EXIT",
            PREVIOUS_CHANNEL to "KEY_PRECH",
            PLAY to "KEY_PLAY",
            PAUSE to "KEY_PAUSE",
            REWIND to "KEY_REWIND",
            FAST_FORWARD to "KEY_FF",
        ) + (0..9).associate { n -> RemoteCommand.digit(n) to "KEY_$n" },
    )
}
