package com.example.samsungremote.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeOnLanTest {

    @Test
    fun `magic packet is six 0xFF bytes and the MAC sixteen times`() {
        val packet = WakeOnLan.magicPacket("98:06:3C:42:AF:FE")!!
        assertEquals(102, packet.size)
        assertTrue(packet.take(6).all { it == 0xFF.toByte() })
        val mac = byteArrayOf(0x98.toByte(), 0x06, 0x3C, 0x42, 0xAF.toByte(), 0xFE.toByte()).toList()
        (0 until 16).forEach { i -> assertEquals(mac, packet.slice(6 + i * 6 until 12 + i * 6)) }
    }

    @Test
    fun `packet goes to both broadcast addresses and the TV's last address`() {
        val phone = Ipv4Subnet.parse("192.168.0.42", 24)
        assertEquals(
            listOf("255.255.255.255", "192.168.0.255", "192.168.0.103"),
            WakeOnLan.targets("192.168.0.103", phone),
        )
        assertEquals(listOf("255.255.255.255"), WakeOnLan.targets(null, null))
        assertEquals("hostnames are skipped", listOf("255.255.255.255"), WakeOnLan.targets("tv.local", null))
    }

    @Test
    fun `dash separators are accepted, bad MACs rejected`() {
        assertEquals(102, WakeOnLan.magicPacket("98-06-3c-42-af-fe")!!.size)
        assertNull(WakeOnLan.magicPacket("98:06:3C:42:AF"))
        assertNull(WakeOnLan.magicPacket("zz:06:3C:42:AF:FE"))
    }
}
