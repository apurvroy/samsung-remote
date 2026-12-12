package com.example.samsungremote.protocol

/**
 * Builds a pulse-distance pattern, the scheme shared by NEC and Samsung32:
 * a leader, then [bitCount] bits sent LSB first as `mark + (short | long) space`, then a stop mark.
 */
internal fun pulseDistancePattern(
    leaderMark: Int,
    leaderSpace: Int,
    bitMark: Int,
    zeroSpace: Int,
    oneSpace: Int,
    bits: Long,
    bitCount: Int = 32,
): IntArray {
    val pattern = IntArray(2 + bitCount * 2 + 1)
    pattern[0] = leaderMark
    pattern[1] = leaderSpace
    for (i in 0 until bitCount) {
        val bitSet = (bits shr i) and 1L == 1L
        pattern[2 + i * 2] = bitMark
        pattern[3 + i * 2] = if (bitSet) oneSpace else zeroSpace
    }
    pattern[pattern.size - 1] = bitMark
    return pattern
}

/** Splits an MSB-first 32-bit hex code (as written in IR databases) into its four on-air bytes. */
internal fun onAirBytes(msbFirstHex: Long): IntArray =
    IntArray(4) { i -> Integer.reverse(((msbFirstHex shr (24 - 8 * i)) and 0xFF).toInt()) ushr 24 }
