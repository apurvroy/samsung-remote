package com.example.samsungremote.protocol

import com.example.samsungremote.profile.IrCode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NecProtocolTest {

    private val lgPower = IrCode(address = 0x04, command = 0x08)

    @Test
    fun `frame bits contain address, inverted address, command, inverted command LSB first`() {
        // Bytes on air: 0x04, 0xFB, 0x08, 0xF7 -> as an LSB-first 32-bit value:
        assertEquals(0xF708FB04L, NecProtocol.toFrameBits(lgPower))
    }

    @Test
    fun `extended NEC sends a 16-bit address instead of address plus inverse`() {
        val code = IrCode(address = 0x1234, command = 0x12)
        assertEquals(0xED121234L, NecProtocol.toFrameBits(code))
    }

    @Test
    fun `encoded frame uses 38 kHz carrier by default`() {
        assertEquals(38_000, NecProtocol.encode(lgPower).carrierFrequencyHz)
    }

    @Test
    fun `profile carrier frequency overrides the default`() {
        assertEquals(40_000, NecProtocol.encode(lgPower, carrierFrequencyHz = 40_000).carrierFrequencyHz)
    }

    @Test
    fun `pattern starts with leader and ends with stop bit`() {
        val pattern = NecProtocol.encode(lgPower).pattern

        assertEquals(NecProtocol.FRAME_PATTERN_LENGTH, pattern.size)
        assertEquals(67, pattern.size)
        assertEquals(9_000, pattern[0])
        assertEquals(4_500, pattern[1])
        assertEquals(562, pattern.last())
    }

    @Test
    fun `every bit is a 562us mark followed by a short or long space`() {
        val pattern = NecProtocol.encode(lgPower).pattern
        val bits = NecProtocol.toFrameBits(lgPower)

        for (i in 0 until 32) {
            assertEquals("mark of bit $i", 562, pattern[2 + 2 * i])
            val expectedSpace = if ((bits shr i) and 1L == 1L) 1_687 else 562
            assertEquals("space of bit $i", expectedSpace, pattern[3 + 2 * i])
        }
    }

    @Test
    fun `LG power produces the exact expected timing pattern`() {
        // 0x04 LSB first = 0010 0000, 0xFB = 1101 1111, 0x08 = 0001 0000, 0xF7 = 1110 1111
        val bitString = "00100000" + "11011111" + "00010000" + "11101111"
        val expected = buildList {
            add(9_000); add(4_500)
            bitString.forEach { add(562); add(if (it == '1') 1_687 else 562) }
            add(562)
        }.toIntArray()

        assertArrayEquals(expected, NecProtocol.encode(lgPower).pattern)
    }

    @Test
    fun `standard frame always lasts 68_030 microseconds`() {
        // Address and command are each paired with their inverse => always 16 ones and 16 zeros.
        val expected = 9_000L + 4_500 + 32 * 562 + 16 * 1_687 + 16 * 562 + 562
        assertEquals(68_030L, expected)
        assertEquals(expected, NecProtocol.encode(lgPower).durationMicros)
        assertEquals(expected, NecProtocol.encode(IrCode(0xAB, 0xCD)).durationMicros)
    }

    @Test
    fun `repeat frame is leader mark, short space, stop bit`() {
        assertArrayEquals(intArrayOf(9_000, 2_250, 562), NecProtocol.repeatSignal().pattern)
    }

    @Test
    fun `command outside one byte is rejected`() {
        assertThrows(IrEncodingException::class.java) { NecProtocol.encode(IrCode(0x04, 0x100)) }
        assertThrows(IrEncodingException::class.java) { NecProtocol.encode(IrCode(0x04, -1)) }
    }

    @Test
    fun `address outside two bytes is rejected`() {
        assertThrows(IrEncodingException::class.java) { NecProtocol.encode(IrCode(0x10000, 0x08)) }
    }

    @Test
    fun `MSB-first hex codes from IR databases decode to address and command`() {
        assertEquals(lgPower, NecProtocol.codeFromMsbFirstHex(0x20DF10EF))
        assertEquals(IrCode(0x04, 0x02), NecProtocol.codeFromMsbFirstHex(0x20DF40BF))
    }

    @Test
    fun `hex decoding recognises extended addresses`() {
        val code = NecProtocol.codeFromMsbFirstHex(0x2C4848B7)
        assertEquals(IrCode(address = 0x1234, command = 0x12), code)
    }

    @Test
    fun `extended code round-trips through hex decoding`() {
        val code = IrCode(address = 0x1234, command = 0x12)
        assertEquals(NecProtocol.toFrameBits(code), NecProtocol.toFrameBits(NecProtocol.codeFromMsbFirstHex(0x2C4848B7)))
    }

    @Test
    fun `hex code with a corrupted command check byte is rejected`() {
        assertThrows(IrEncodingException::class.java) { NecProtocol.codeFromMsbFirstHex(0x20DF10EE) }
    }
}
