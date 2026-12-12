package com.example.samsungremote.protocol

import com.example.samsungremote.ir.IrSignal
import com.example.samsungremote.profile.IrCode

/**
 * NEC infrared protocol (used by LG, many Chinese brands, set-top boxes, ...).
 *
 * Frame layout (all durations in microseconds, carrier 38 kHz):
 * ```
 *   9000 mark + 4500 space                      leader
 *   32 bits, least-significant bit first:
 *     address, ~address  (or 16-bit address for "extended NEC")
 *     command, ~command
 *   562 mark                                    stop bit
 * ```
 * Each bit is a 562 µs mark followed by a 562 µs space (logical 0) or 1687 µs space (logical 1).
 * A button held down sends the full frame once, then a short repeat frame every 108 ms.
 */
object NecProtocol : IrProtocol {

    const val CARRIER_FREQUENCY_HZ = 38_000

    const val LEADER_MARK = 9_000
    const val LEADER_SPACE = 4_500
    const val REPEAT_SPACE = 2_250
    const val BIT_MARK = 562
    const val ZERO_SPACE = 562
    const val ONE_SPACE = 1_687

    /** 2 leader entries + 32 bits × (mark, space) + stop mark. */
    const val FRAME_PATTERN_LENGTH = 2 + 32 * 2 + 1

    override val type = IrProtocolType.NEC
    override val defaultCarrierFrequencyHz = CARRIER_FREQUENCY_HZ

    override fun encode(code: IrCode, carrierFrequencyHz: Int): IrSignal {
        if (code.command !in 0..0xFF) {
            throw IrEncodingException("NEC command must be 0x00..0xFF, was 0x%X".format(code.command))
        }
        if (code.address !in 0..0xFFFF) {
            throw IrEncodingException("NEC address must be 0x0000..0xFFFF, was 0x%X".format(code.address))
        }
        return IrSignal(carrierFrequencyHz, framePattern(toFrameBits(code)))
    }

    /** The short "button still held" frame. */
    fun repeatSignal(carrierFrequencyHz: Int = CARRIER_FREQUENCY_HZ): IrSignal =
        IrSignal(carrierFrequencyHz, intArrayOf(LEADER_MARK, REPEAT_SPACE, BIT_MARK))

    /**
     * Packs [code] into the 32 bits sent over the air, as an LSB-first value
     * (bit 0 is transmitted first).
     *
     * Addresses above 0xFF use extended NEC: the second byte is the address high byte
     * instead of the inverted address.
     */
    fun toFrameBits(code: IrCode): Long {
        val addressBits = if (code.address <= 0xFF) {
            code.address or (code.address.inv() and 0xFF shl 8)
        } else {
            code.address
        }
        val commandBits = code.command or (code.command.inv() and 0xFF shl 8)
        return (addressBits.toLong() and 0xFFFF) or ((commandBits.toLong() and 0xFFFF) shl 16)
    }

    private fun framePattern(bits: Long): IntArray =
        pulseDistancePattern(LEADER_MARK, LEADER_SPACE, BIT_MARK, ZERO_SPACE, ONE_SPACE, bits)

    /**
     * Converts the 32-bit hex codes found in LIRC files, Arduino IRremote dumps and online
     * databases (written MSB-first, e.g. LG power = `0x20DF10EF`) into an [IrCode].
     *
     * If the second byte is the inverse of the first the code is treated as standard NEC;
     * otherwise as extended NEC with a 16-bit address. Both produce identical bits on air.
     *
     * @throws IrEncodingException if the command byte is not followed by its inverse.
     */
    fun codeFromMsbFirstHex(value: Long): IrCode {
        val (b0, b1, b2, b3) = onAirBytes(value).toList()
        if (b3 != b2.inv() and 0xFF) {
            throw IrEncodingException("Not a valid NEC code: 0x%08X (command check byte mismatch)".format(value))
        }
        val address = if (b1 == b0.inv() and 0xFF) b0 else b0 or (b1 shl 8)
        return IrCode(address = address, command = b2)
    }
}
