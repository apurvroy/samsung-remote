package com.example.samsungremote.ir

/**
 * The thinnest possible wrapper around the platform IR transmitter.
 *
 * Everything above this interface is plain Kotlin, which is what lets the controller,
 * protocol encoders and repository be unit-tested on the JVM without a device.
 */
interface IrHardware {
    /** Mirrors `ConsumerIrManager.hasIrEmitter()`; false when the service does not exist at all. */
    fun hasIrEmitter(): Boolean

    /**
     * Mirrors `ConsumerIrManager.getCarrierFrequencies()`.
     * Returns null when the HAL does not report its ranges (common on real devices).
     */
    fun carrierFrequencies(): List<FrequencyRange>?

    /** Mirrors `ConsumerIrManager.transmit()`. Blocks until the burst has been sent. */
    fun transmit(carrierFrequencyHz: Int, pattern: IntArray)
}
