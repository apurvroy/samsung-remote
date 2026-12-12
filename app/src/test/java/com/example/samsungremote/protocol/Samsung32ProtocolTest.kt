package com.example.samsungremote.protocol

import com.example.samsungremote.profile.IrCode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class Samsung32ProtocolTest {

    private val samsungPower = IrCode(address = 0x07, command = 0x02)

    @Test
    fun `frame bits contain address twice, then command and inverted command, LSB first`() {
        // Bytes on air: 0x07, 0x07, 0x02, 0xFD -> as an LSB-first 32-bit value:
        assertEquals(0xFD020707L, Samsung32Protocol.toFrameBits(samsungPower))
    }

    @Test
    fun `encoded frame uses 38 kHz carrier by default`() {
        assertEquals(38_000, Samsung32Protocol.encode(samsungPower).carrierFrequencyHz)
    }

    @Test
    fun `Samsung power produces the exact expected timing pattern`() {
        // 0x07 LSB first = 1110 0000, 0x02 = 0100 0000, 0xFD = 1011 1111
        val bitString = "11100000" + "11100000" + "01000000" + "10111111"
        val expected = buildList {
            add(4_500); add(4_500)
            bitString.forEach { add(560); add(if (it == '1') 1_690 else 560) }
            add(560)
        }.toIntArray()

        val pattern = Samsung32Protocol.encode(samsungPower).pattern
        assertEquals(Samsung32Protocol.FRAME_PATTERN_LENGTH, pattern.size)
        assertArrayEquals(expected, pattern)
    }

    @Test
    fun `leader differs from NEC`() {
        val pattern = Samsung32Protocol.encode(samsungPower).pattern
        assertEquals(4_500, pattern[0])
        assertEquals(4_500, pattern[1])
    }

    @Test
    fun `address and command outside one byte are rejected`() {
        assertThrows(IrEncodingException::class.java) { Samsung32Protocol.encode(IrCode(0x100, 0x02)) }
        assertThrows(IrEncodingException::class.java) { Samsung32Protocol.encode(IrCode(0x07, 0x100)) }
    }

    @Test
    fun `MSB-first hex codes decode to address and command`() {
        assertEquals(samsungPower, Samsung32Protocol.codeFromMsbFirstHex(0xE0E040BF))
        assertEquals(IrCode(0x07, 0x07), Samsung32Protocol.codeFromMsbFirstHex(0xE0E0E01F))
    }

    @Test
    fun `hex codes with mismatched address or bad check byte are rejected`() {
        // NEC-style code (address followed by its inverse) is not Samsung32.
        assertThrows(IrEncodingException::class.java) { Samsung32Protocol.codeFromMsbFirstHex(0x20DF10EF) }
        assertThrows(IrEncodingException::class.java) { Samsung32Protocol.codeFromMsbFirstHex(0xE0E040BE) }
    }

    @Test
    fun `registry provides the Samsung32 encoder`() {
        assertEquals(Samsung32Protocol, IrProtocolRegistry()[IrProtocolType.SAMSUNG32])
    }
}
