package com.example.samsungremote.ir

import android.content.Context
import android.hardware.ConsumerIrManager

/** [IrHardware] backed by Android's [ConsumerIrManager]. */
class ConsumerIrHardware(context: Context) : IrHardware {

    // getSystemService returns null on devices whose build has no consumer IR service.
    private val irManager: ConsumerIrManager? =
        context.applicationContext.getSystemService(ConsumerIrManager::class.java)

    override fun hasIrEmitter(): Boolean = irManager?.hasIrEmitter() == true

    override fun carrierFrequencies(): List<FrequencyRange>? =
        irManager?.carrierFrequencies?.map { FrequencyRange(it.minFrequency, it.maxFrequency) }

    override fun transmit(carrierFrequencyHz: Int, pattern: IntArray) {
        val manager = checkNotNull(irManager) { "ConsumerIrManager is not available on this device" }
        manager.transmit(carrierFrequencyHz, pattern)
    }
}
