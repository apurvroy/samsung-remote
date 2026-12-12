package com.example.samsungremote.ir

/**
 * A fully encoded infrared burst, ready to hand to the IR hardware.
 *
 * @property carrierFrequencyHz Frequency the IR LED is modulated at while "on" (e.g. 38 000 Hz).
 * @property pattern Alternating on/off durations in microseconds, starting with an "on" (mark).
 */
class IrSignal(
    val carrierFrequencyHz: Int,
    val pattern: IntArray,
) {
    /** Total air time of the burst in microseconds. */
    val durationMicros: Long get() = pattern.fold(0L) { acc, d -> acc + d }

    override fun equals(other: Any?): Boolean =
        other is IrSignal &&
            other.carrierFrequencyHz == carrierFrequencyHz &&
            other.pattern.contentEquals(pattern)

    override fun hashCode(): Int = 31 * carrierFrequencyHz + pattern.contentHashCode()

    override fun toString(): String =
        "IrSignal(carrier=${carrierFrequencyHz}Hz, entries=${pattern.size}, duration=${durationMicros}us)"
}

/** Inclusive carrier frequency range supported by the IR emitter, in Hz. */
data class FrequencyRange(val minHz: Int, val maxHz: Int) {
    operator fun contains(frequencyHz: Int): Boolean = frequencyHz in minHz..maxHz
}
