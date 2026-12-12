package com.example.samsungremote.protocol

import com.example.samsungremote.ir.IrSignal
import com.example.samsungremote.profile.IrCode

/**
 * Samsung32 infrared protocol, used by Samsung TVs.
 *
 * It is NEC-like, with two differences: a shorter 4500 µs leader mark, and the address byte is
 * sent twice rather than followed by its inverse.
 * ```
 *   4500 mark + 4500 space                      leader
 *   32 bits, least-significant bit first:
 *     address, address, command, ~command
 *   560 mark                                    stop bit
 * ```
 * Each bit is a 560 µs mark followed by a 560 µs space (0) or 1690 µs space (1), at 38 kHz.
 * Samsung TVs expect the full frame to be re-sent while a button is held (no repeat frame).
 */
object Samsung32Protocol : IrProtocol {

    const val CARRIER_FREQUENCY_HZ = 38_000

    const val LEADER_MARK = 4_500
    const val LEADER_SPACE = 4_500
    const val BIT_MARK = 560
    const val ZERO_SPACE = 560
    const val ONE_SPACE = 1_690

    /** 2 leader entries + 32 bits × (mark, space) + stop mark. */
    const val FRAME_PATTERN_LENGTH = 2 + 32 * 2 + 1

    override val type = IrProtocolType.SAMSUNG32
    override val defaultCarrierFrequencyHz = CARRIER_FREQUENCY_HZ

    override fun encode(code: IrCode, carrierFrequencyHz: Int): IrSignal {
        if (code.address !in 0..0xFF) {
            throw IrEncodingException("Samsung32 address must be 0x00..0xFF, was 0x%X".format(code.address))
        }
        if (code.command !in 0..0xFF) {
            throw IrEncodingException("Samsung32 command must be 0x00..0xFF, was 0x%X".format(code.command))
        }
        val pattern = pulseDistancePattern(LEADER_MARK, LEADER_SPACE, BIT_MARK, ZERO_SPACE, ONE_SPACE, toFrameBits(code))
        return IrSignal(carrierFrequencyHz, pattern)
    }

    /** The 32 bits sent over the air as an LSB-first value (bit 0 is transmitted first). */
    fun toFrameBits(code: IrCode): Long {
        val address = code.address.toLong() and 0xFF
        val command = code.command.toLong() and 0xFF
        return address or (address shl 8) or (command shl 16) or ((command.inv() and 0xFF) shl 24)
    }

    /**
     * Converts the MSB-first hex codes found in IR databases (Samsung TV power = `0xE0E040BF`)
     * into an [IrCode].
     *
     * @throws IrEncodingException if the two address bytes differ or the command check byte is wrong.
     */
    fun codeFromMsbFirstHex(value: Long): IrCode {
        val (b0, b1, b2, b3) = onAirBytes(value).toList()
        if (b0 != b1 || b3 != b2.inv() and 0xFF) {
            throw IrEncodingException("Not a valid Samsung32 code: 0x%08X".format(value))
        }
        return IrCode(address = b0, command = b2)
    }
}
