package com.example.samsungremote.ir

import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteResult
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultIrRemoteControllerTest {

    private val dispatcher = StandardTestDispatcher()
    private val hardware = FakeIrHardware()
    private val controller = DefaultIrRemoteController(hardware, dispatcher)
    private val validSignal = IrSignal(38_000, intArrayOf(9_000, 4_500, 562))

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    @Test
    fun `transmits valid signal unchanged`() = test {
        assertEquals(RemoteResult.Success, controller.transmit(validSignal))
        assertEquals(listOf(validSignal), hardware.transmitted)
    }

    @Test
    fun `device without IR emitter reports NoIrEmitter and never transmits`() = test {
        hardware.hasEmitter = false

        assertFalse(controller.isIrSupported())
        assertEquals(RemoteResult.Failure(RemoteError.NoIrEmitter), controller.transmit(validSignal))
        assertTrue(hardware.transmitted.isEmpty())
    }

    @Test
    fun `frequency outside every supported range is rejected`() = test {
        hardware.frequencies = listOf(FrequencyRange(36_000, 40_000))

        val result = controller.transmit(IrSignal(56_000, validSignal.pattern))

        assertEquals(
            RemoteResult.Failure(RemoteError.UnsupportedFrequency(56_000, hardware.frequencies!!)),
            result,
        )
        assertTrue(hardware.transmitted.isEmpty())
    }

    @Test
    fun `unknown frequency ranges do not block transmission`() = test {
        hardware.frequencies = null
        assertEquals(RemoteResult.Success, controller.transmit(validSignal))

        hardware.frequencies = emptyList()
        assertEquals(RemoteResult.Success, controller.transmit(validSignal))
    }

    @Test
    fun `empty pattern is invalid`() = test {
        val result = controller.transmit(IrSignal(38_000, intArrayOf()))
        assertTrue((result as RemoteResult.Failure).error is RemoteError.InvalidPattern)
    }

    @Test
    fun `non-positive durations are invalid`() = test {
        val result = controller.transmit(IrSignal(38_000, intArrayOf(9_000, 0, 562)))
        assertTrue((result as RemoteResult.Failure).error is RemoteError.InvalidPattern)
        assertTrue(hardware.transmitted.isEmpty())
    }

    @Test
    fun `pattern longer than two seconds is invalid`() = test {
        val result = controller.transmit(IrSignal(38_000, intArrayOf(1_000_000, 1_000_000, 1)))
        assertTrue((result as RemoteResult.Failure).error is RemoteError.InvalidPattern)
    }

    @Test
    fun `hardware rejecting the pattern maps to InvalidPattern`() = test {
        hardware.failWith = IllegalArgumentException("bad pattern")
        assertEquals(
            RemoteResult.Failure(RemoteError.InvalidPattern("bad pattern")),
            controller.transmit(validSignal),
        )
    }

    @Test
    fun `other hardware errors map to TransmissionFailed`() = test {
        hardware.failWith = SecurityException("TRANSMIT_IR not granted")
        assertEquals(
            RemoteResult.Failure(RemoteError.TransmissionFailed("TRANSMIT_IR not granted")),
            controller.transmit(validSignal),
        )
    }
}
