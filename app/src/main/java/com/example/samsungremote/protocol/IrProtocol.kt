package com.example.samsungremote.protocol

import com.example.samsungremote.ir.IrSignal
import com.example.samsungremote.profile.IrCode

/** Identifies an IR protocol; profiles reference protocols by this id. */
enum class IrProtocolType { NEC, SAMSUNG32 }

/**
 * Turns a logical [IrCode] (address + command) into a timed on/off [IrSignal].
 *
 * Implementations are pure Kotlin so they can be unit-tested without Android.
 */
interface IrProtocol {
    val type: IrProtocolType

    /** Carrier frequency the protocol is normally modulated at, in Hz. */
    val defaultCarrierFrequencyHz: Int

    /** @throws IrEncodingException if [code] cannot be represented in this protocol. */
    fun encode(code: IrCode, carrierFrequencyHz: Int = defaultCarrierFrequencyHz): IrSignal
}

class IrEncodingException(message: String) : IllegalArgumentException(message)
