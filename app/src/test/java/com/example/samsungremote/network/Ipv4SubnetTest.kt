package com.example.samsungremote.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Ipv4SubnetTest {

    @Test
    fun `a slash-24 has 253 other hosts, nearest first`() {
        val hosts = Ipv4Subnet.parse("192.168.0.42", 24)!!.hosts()
        assertEquals(253, hosts.size)
        assertFalse("the phone itself is skipped", "192.168.0.42" in hosts)
        assertFalse("network address", "192.168.0.0" in hosts)
        assertFalse("broadcast address", "192.168.0.255" in hosts)
        assertEquals(setOf("192.168.0.41", "192.168.0.43"), hosts.take(2).toSet())
        assertTrue("192.168.0.103" in hosts)
    }

    @Test
    fun `large networks are limited to the phone's slash-24`() {
        val hosts = Ipv4Subnet.parse("10.1.2.3", 16)!!.hosts()
        assertEquals(253, hosts.size)
        assertTrue(hosts.all { it.startsWith("10.1.2.") })
    }

    @Test
    fun `small networks are scanned exactly`() {
        assertEquals(listOf("127.0.0.1"), Ipv4Subnet.parse("127.0.0.2", 30)!!.hosts())
    }

    @Test
    fun `label and parsing`() {
        assertEquals("192.168.0.x", Ipv4Subnet.parse("192.168.0.42", 24)!!.label)
        assertNull(Ipv4Subnet.parse("192.168.0", 24))
        assertNull(Ipv4Subnet.parse("192.168.0.300", 24))
        assertEquals("255.1.0.9", Ipv4Subnet.format(Ipv4Subnet.parse("255.1.0.9", 24)!!.address))
    }

    @Test
    fun `broadcast address covers the whole network`() {
        assertEquals("192.168.0.255", Ipv4Subnet.parse("192.168.0.42", 24)!!.broadcastAddress)
        assertEquals("10.3.255.255", Ipv4Subnet.parse("10.2.7.9", 15)!!.broadcastAddress)
        assertEquals("192.168.0.42", Ipv4Subnet.parse("192.168.0.42", 24)!!.hostAddress)
    }
}
