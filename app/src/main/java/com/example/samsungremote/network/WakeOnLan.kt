package com.example.samsungremote.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Wake-on-LAN: a "magic packet" sent on the local network that asks a sleeping device to
 * turn on. Samsung TVs honour it only if "Power On with Mobile" (or similar) is enabled.
 *
 * Routers and TVs differ in which packet they let through, so it goes to the limited broadcast
 * address, the Wi-Fi network's own broadcast address and the TV's last address, on ports 9 and 7.
 */
open class WakeOnLan(private val localNetwork: LocalNetwork? = null) {

    /** Returns false if [mac] isn't a valid MAC address or nothing could be sent. */
    open suspend fun wake(mac: String, host: String? = null): Boolean = withContext(Dispatchers.IO) {
        val packet = magicPacket(mac) ?: return@withContext false
        val targets = targets(host, runCatching { localNetwork?.wifiAddress() }.getOrNull())
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                var sent = 0
                repeat(REPEATS) {
                    for (target in targets) for (port in PORTS) {
                        runCatching {
                            socket.send(DatagramPacket(packet, packet.size, InetAddress.getByName(target), port))
                            sent++
                        }
                    }
                }
                sent > 0
            }
        }.getOrDefault(false)
    }

    companion object {
        val PORTS = listOf(9, 7)
        private const val REPEATS = 3

        /** Where the packet goes. [host] is used only when it's an IPv4 address (no DNS lookups). */
        fun targets(host: String?, subnet: Ipv4Subnet?): List<String> = listOfNotNull(
            "255.255.255.255",
            subnet?.broadcastAddress,
            host?.takeIf { Ipv4Subnet.parse(it, 32) != null },
        ).distinct()

        /** 6 × 0xFF followed by the MAC address repeated 16 times. */
        fun magicPacket(mac: String): ByteArray? {
            val bytes = mac.split(':', '-').takeIf { it.size == 6 }
                ?.map { it.toIntOrNull(16)?.takeIf { b -> b in 0..255 } ?: return null }
                ?: return null
            return ByteArray(6) { 0xFF.toByte() } + ByteArray(16 * 6) { bytes[it % 6].toByte() }
        }
    }
}
