package com.example.samsungremote.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException

/** Asks the devices on the local network to announce themselves; returns the addresses that answered. */
fun interface SsdpSearch {
    suspend fun search(local: Ipv4Subnet?): Set<String>
}

/**
 * SSDP (UPnP) search: one multicast question, and every smart TV answers with a unicast reply.
 *
 * It finds TVs outside the /24 that the address scan covers (large home and office networks),
 * and needs no multicast lock because the replies are sent straight to the phone.
 */
class UdpSsdpSearch(
    private val target: InetSocketAddress = InetSocketAddress("239.255.255.250", 1900),
    private val listenMs: Long = 1_500,
    private val searchTargets: List<String> = listOf(
        "urn:samsung.com:device:RemoteControlReceiver:1",
        "urn:dial-multiscreen-org:service:dial:1",
    ),
) : SsdpSearch {

    override suspend fun search(local: Ipv4Subnet?): Set<String> = withContext(Dispatchers.IO) {
        val hosts = linkedSetOf<String>()
        runCatching {
            MulticastSocket(0).use { socket ->
                // Send through the Wi-Fi interface even when mobile data is the default route.
                local?.let {
                    runCatching {
                        socket.networkInterface = NetworkInterface.getByInetAddress(InetAddress.getByName(it.hostAddress))
                    }
                }
                socket.timeToLive = 2
                socket.soTimeout = 250
                for (searchTarget in searchTargets) {
                    val bytes = request(searchTarget).toByteArray(Charsets.US_ASCII)
                    repeat(2) { socket.send(DatagramPacket(bytes, bytes.size, target)) }
                }
                val deadline = System.nanoTime() + listenMs * 1_000_000
                val buffer = ByteArray(2048)
                while (System.nanoTime() < deadline) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    if (isSearchResponse(String(packet.data, 0, packet.length, Charsets.US_ASCII))) {
                        packet.address?.hostAddress?.let(hosts::add)
                    }
                }
            }
        }
        hosts
    }

    companion object {
        fun request(searchTarget: String): String =
            "M-SEARCH * HTTP/1.1\r\n" +
                "HOST: 239.255.255.250:1900\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: 1\r\n" +
                "ST: $searchTarget\r\n\r\n"

        fun isSearchResponse(message: String): Boolean = message.startsWith("HTTP/1.1 200")
    }
}
