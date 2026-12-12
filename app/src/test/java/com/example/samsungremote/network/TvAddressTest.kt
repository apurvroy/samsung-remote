package com.example.samsungremote.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvAddressTest {

    @Test
    fun `accepts IPv4 addresses and trims whitespace`() {
        assertEquals("192.168.1.20", TvAddress.normalize(" 192.168.1.20 "))
        assertEquals("10.0.0.1", TvAddress.normalize("10.0.0.1"))
    }

    @Test
    fun `accepts hostnames`() {
        assertEquals("samsung-tv.local", TvAddress.normalize("samsung-tv.local"))
    }

    @Test
    fun `rejects malformed addresses`() {
        listOf("", "192.168.1", "192.168.1.300", "192.168..1", "tv address", "http://192.168.1.2", "-tv")
            .forEach { assertNull(it, TvAddress.normalize(it)) }
    }
}
