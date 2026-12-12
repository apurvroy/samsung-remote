package com.example.samsungremote.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Reads the phone's Wi-Fi IPv4 address and prefix from the active network.
 *
 * When the phone itself is the hotspot the TV is connected to, Android reports no Wi-Fi network
 * at all, so the hotspot's interface is looked up directly.
 */
class AndroidLocalNetwork(context: Context) : LocalNetwork {

    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override fun wifiAddress(): Ipv4Subnet? {
        return connectedNetworkAddress() ?: localInterfaceAddress()
    }

    @Suppress("DEPRECATION") // allNetworks: a callback would be overkill for a one-off lookup
    private fun connectedNetworkAddress(): Ipv4Subnet? {
        val manager = connectivity ?: return null
        // Prefer the active network, but look at all networks: a VPN can be the active one.
        val networks = listOfNotNull(manager.activeNetwork) + manager.allNetworks
        for (network in networks.distinct()) {
            val capabilities = manager.getNetworkCapabilities(network) ?: continue
            if (!capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            ) continue
            val link = manager.getLinkProperties(network) ?: continue
            val ipv4 = link.linkAddresses.firstOrNull { it.address is Inet4Address } ?: continue
            return Ipv4Subnet.parse(ipv4.address.hostAddress ?: continue, ipv4.prefixLength)
        }
        return null
    }

    /** A private IPv4 address on a Wi-Fi-like interface (hotspot, Wi-Fi Direct, USB/Ethernet tethering). */
    private fun localInterfaceAddress(): Ipv4Subnet? = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && !it.isLoopback && !it.isPointToPoint && MOBILE_PREFIXES.none(it.name::startsWith) }
            .flatMap { it.interfaceAddresses.asSequence() }
            .firstOrNull { it.address is Inet4Address && it.address.isSiteLocalAddress }
            ?.let { Ipv4Subnet.parse(it.address.hostAddress ?: return@let null, it.networkPrefixLength.toInt()) }
    }.getOrNull()

    private companion object {
        /** Mobile-data and virtual interfaces: there's no TV behind those. */
        val MOBILE_PREFIXES = listOf("rmnet", "ccmni", "pdp", "ppp", "tun", "dummy", "v4-", "clat")
    }
}
