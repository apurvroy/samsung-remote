package com.example.samsungremote.ir

/** In-memory [IrHardware] that records transmissions instead of blinking an LED. */
class FakeIrHardware(
    var hasEmitter: Boolean = true,
    var frequencies: List<FrequencyRange>? = listOf(FrequencyRange(30_000, 60_000)),
    var failWith: Exception? = null,
) : IrHardware {

    val transmitted = mutableListOf<IrSignal>()

    override fun hasIrEmitter() = hasEmitter

    override fun carrierFrequencies() = frequencies

    override fun transmit(carrierFrequencyHz: Int, pattern: IntArray) {
        failWith?.let { throw it }
        transmitted += IrSignal(carrierFrequencyHz, pattern.copyOf())
    }
}
