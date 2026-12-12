package com.example.samsungremote.profile.catalog

import com.example.samsungremote.profile.IrCode
import com.example.samsungremote.profile.RemoteCommand
import com.example.samsungremote.profile.RemoteCommand.*
import com.example.samsungremote.profile.TvPlatform
import com.example.samsungremote.profile.TvProfile
import com.example.samsungremote.protocol.IrProtocolType
import com.example.samsungremote.protocol.NecProtocol

/**
 * LG TVs (most LCD/LED/OLED models from ~2008 onward, including webOS) use NEC with address 0x04.
 *
 * The comments show the same code in the MSB-first hex form used by LIRC / IRremote dumps,
 * e.g. power = 0x20DF10EF. [NecProtocol.codeFromMsbFirstHex] converts between the two.
 */
object LgTvProfiles {

    private const val LG_ADDRESS = 0x04

    private fun lg(command: Int) = IrCode(LG_ADDRESS, command)

    val lgNecTv = TvProfile(
        id = "lg-nec",
        manufacturer = "LG",
        model = null,
        platform = TvPlatform.LG_WEBOS,
        protocol = IrProtocolType.NEC,
        carrierFrequencyHz = NecProtocol.CARRIER_FREQUENCY_HZ,
        commands = mapOf(
            POWER to lg(0x08),        // 20DF10EF
            VOLUME_UP to lg(0x02),    // 20DF40BF
            VOLUME_DOWN to lg(0x03),  // 20DFC03F
            MUTE to lg(0x09),         // 20DF906F
            CHANNEL_UP to lg(0x00),   // 20DF00FF
            CHANNEL_DOWN to lg(0x01), // 20DF807F
            UP to lg(0x40),           // 20DF02FD
            DOWN to lg(0x41),         // 20DF827D
            LEFT to lg(0x07),         // 20DFE01F
            RIGHT to lg(0x06),        // 20DF609F
            OK to lg(0x44),           // 20DF22DD
            BACK to lg(0x28),         // 20DF14EB
            HOME to lg(0x7C),         // 20DF3EC1
            MENU to lg(0x43),         // 20DFC23D (Settings)
            INPUT to lg(0x0B),        // 20DFD02F
            INFO to lg(0xAA),         // 20DF55AA
            GUIDE to lg(0xA9),        // 20DF956A
            EXIT to lg(0x5B),         // 20DFDA25
            PREVIOUS_CHANNEL to lg(0x1A), // 20DF58A7 (Q.View)
            PLAY to lg(0xB0),         // 20DF0DF2
            PAUSE to lg(0xBA),        // 20DF5DA2
            REWIND to lg(0x8F),       // 20DFF10E
            FAST_FORWARD to lg(0x8E), // 20DF718E
        ) + (0..9).associate { n -> RemoteCommand.digit(n) to lg(0x10 + n) }, // 0 = 20DF08F7 ... 9 = 20DF9867
    )
}
