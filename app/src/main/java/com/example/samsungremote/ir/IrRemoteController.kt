package com.example.samsungremote.ir

import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Hardware-facing abstraction: "send this IR signal, and tell me what went wrong if it failed". */
interface IrRemoteController {
    /** Whether this device has a usable IR emitter. */
    fun isIrSupported(): Boolean

    /** Validates [signal] against the hardware's capabilities and transmits it. */
    suspend fun transmit(signal: IrSignal): RemoteResult
}

/**
 * Default [IrRemoteController]: validates the signal, then transmits it on a background
 * dispatcher (transmit() blocks for the whole burst) and serialises bursts so that two quick
 * taps never interleave on the IR LED.
 */
class DefaultIrRemoteController(
    private val hardware: IrHardware,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : IrRemoteController {

    private val transmitLock = Mutex()

    override fun isIrSupported(): Boolean = hardware.hasIrEmitter()

    override suspend fun transmit(signal: IrSignal): RemoteResult {
        if (!hardware.hasIrEmitter()) return RemoteResult.Failure(RemoteError.NoIrEmitter)

        validatePattern(signal.pattern)?.let { return RemoteResult.Failure(it) }

        val ranges = hardware.carrierFrequencies()
        // A null or empty list means the HAL did not report ranges; let the hardware decide.
        if (!ranges.isNullOrEmpty() && ranges.none { signal.carrierFrequencyHz in it }) {
            return RemoteResult.Failure(
                RemoteError.UnsupportedFrequency(signal.carrierFrequencyHz, ranges)
            )
        }

        return transmitLock.withLock {
            withContext(ioDispatcher) {
                try {
                    hardware.transmit(signal.carrierFrequencyHz, signal.pattern)
                    RemoteResult.Success
                } catch (e: IllegalArgumentException) {
                    // Thrown by ConsumerIrManager for patterns the HAL rejects.
                    RemoteResult.Failure(RemoteError.InvalidPattern(e.message ?: "rejected by IR hardware"))
                } catch (e: Exception) {
                    // SecurityException (missing permission), RemoteException, HAL errors, ...
                    RemoteResult.Failure(RemoteError.TransmissionFailed(e.message))
                }
            }
        }
    }

    private fun validatePattern(pattern: IntArray): RemoteError.InvalidPattern? = when {
        pattern.isEmpty() -> RemoteError.InvalidPattern("pattern is empty")
        pattern.any { it <= 0 } -> RemoteError.InvalidPattern("pattern contains non-positive durations")
        pattern.sumOf { it.toLong() } > MAX_PATTERN_DURATION_MICROS ->
            RemoteError.InvalidPattern("pattern is longer than ${MAX_PATTERN_DURATION_MICROS / 1000} ms")
        else -> null
    }

    companion object {
        /** ConsumerIrManager rejects patterns whose total duration exceeds two seconds. */
        const val MAX_PATTERN_DURATION_MICROS = 2_000_000L
    }
}
