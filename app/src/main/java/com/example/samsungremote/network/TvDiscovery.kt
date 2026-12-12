package com.example.samsungremote.network

/** What the TV says about itself. */
data class TvDeviceInfo(
    val host: String,
    val id: String?,
    val name: String,
    val model: String?,
    val wifiMac: String?,
    val powerState: TvPowerState = TvPowerState.UNKNOWN,
)

/** Finds TVs on the phone's Wi-Fi network. */
interface TvDiscovery {
    /** Scans the network the phone is on. */
    suspend fun discover(): DiscoveryResult

    /** Asks the device at [host] what it is; null if it isn't a supported TV or doesn't answer. */
    suspend fun deviceInfo(host: String): TvDeviceInfo?
}

sealed interface DiscoveryResult {
    data object NotOnWifi : DiscoveryResult
    /** [network] is the searched range, e.g. "192.168.0.x", for display. */
    data class Found(val network: String, val tvs: List<TvDeviceInfo>) : DiscoveryResult
}

/** The phone's own IPv4 address on the Wi-Fi network. */
fun interface LocalNetwork {
    fun wifiAddress(): Ipv4Subnet?
}

/**
 * An IPv4 address with its prefix length, e.g. 192.168.0.42/24.
 */
data class Ipv4Subnet(val address: Int, val prefixLength: Int) {

    /**
     * Every other host address in the network, nearest to the phone first. Large networks are
     * limited to the /24 around the phone so a scan stays quick.
     */
    fun hosts(): List<String> {
        val prefix = prefixLength.coerceIn(MIN_SCANNED_PREFIX, 30)
        val mask = if (prefix == 0) 0 else -1 shl (32 - prefix)
        val network = address and mask
        val broadcast = network or mask.inv()
        return ((network + 1) until broadcast)
            .filter { it != address }
            .sortedBy { kotlin.math.abs(it.toLong() - address.toLong()) }
            .map(::format)
    }

    /** The network's broadcast address, e.g. 192.168.0.255 for 192.168.0.42/24. */
    val broadcastAddress: String
        get() {
            val prefix = prefixLength.coerceIn(0, 32)
            val mask = if (prefix == 0) 0 else -1 shl (32 - prefix)
            return format(address or mask.inv())
        }

    /** The phone's own address, e.g. "192.168.0.42". */
    val hostAddress: String get() = format(address)

    /** "192.168.0.x" style label for the scanned range. */
    val label: String
        get() = if (prefixLength >= MIN_SCANNED_PREFIX) format(address).substringBeforeLast('.') + ".x" else format(address)

    companion object {
        private const val MIN_SCANNED_PREFIX = 24

        fun parse(address: String, prefixLength: Int): Ipv4Subnet? {
            val parts = address.split('.').map { it.toIntOrNull() ?: return null }
            if (parts.size != 4 || parts.any { it !in 0..255 }) return null
            return Ipv4Subnet(parts.fold(0) { acc, b -> (acc shl 8) or b }, prefixLength)
        }

        fun format(ip: Int): String = (3 downTo 0).joinToString(".") { ((ip ushr (it * 8)) and 0xFF).toString() }
    }
}
