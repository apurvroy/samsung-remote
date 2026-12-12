package com.example.samsungremote.network

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.concurrent.thread

class UdpSsdpSearchTest {

    private val loopback = InetAddress.getByName("127.0.0.1")

    @Test
    fun `devices that answer the search are returned by address`() = runBlocking {
        DatagramSocket(0, loopback).use { tv ->
            val questions = mutableListOf<String>()
            val responder = thread {
                val buffer = ByteArray(1024)
                val question = DatagramPacket(buffer, buffer.size)
                tv.receive(question)
                questions += String(question.data, 0, question.length)
                val answer = "HTTP/1.1 200 OK\r\nST: urn:samsung.com:device:RemoteControlReceiver:1\r\n\r\n".toByteArray()
                tv.send(DatagramPacket(answer, answer.size, question.socketAddress))
            }

            val found = UdpSsdpSearch(target = InetSocketAddress(loopback, tv.localPort), listenMs = 600).search(null)

            responder.join(2_000)
            assertEquals(setOf("127.0.0.1"), found)
            assertTrue(questions.single().startsWith("M-SEARCH * HTTP/1.1"))
            assertTrue(questions.single().contains("MAN: \"ssdp:discover\""))
        }
    }

    @Test
    fun `no answer means no devices`() = runBlocking {
        DatagramSocket(0, loopback).use { silent ->
            val search = UdpSsdpSearch(target = InetSocketAddress(loopback, silent.localPort), listenMs = 300)
            assertEquals(emptySet<String>(), search.search(null))
        }
    }

    @Test
    fun `only search responses count, not other devices' announcements`() {
        assertTrue(UdpSsdpSearch.isSearchResponse("HTTP/1.1 200 OK\r\nLOCATION: http://192.168.0.103:9197/dmr\r\n"))
        assertFalse(UdpSsdpSearch.isSearchResponse("NOTIFY * HTTP/1.1\r\nNTS: ssdp:alive\r\n"))
    }
}
