package com.example.samsungremote.network.samsung

import com.example.samsungremote.network.DiscoveryResult
import com.example.samsungremote.network.LocalNetwork
import com.example.samsungremote.network.SsdpSearch
import com.example.samsungremote.network.TvDeviceInfo
import com.example.samsungremote.network.TvDiscovery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Finds Samsung TVs by asking every address on the phone's Wi-Fi network for `/api/v2/`.
 *
 * A full /24 scan takes a few seconds. Addresses nearest to the phone are tried first. An SSDP
 * search runs alongside it, so TVs outside that /24 (large networks) are found too.
 */
class SamsungLanDiscovery(
    private val localNetwork: LocalNetwork,
    private val parallelism: Int = 48,
    private val infoPort: Int = 8001,
    client: OkHttpClient? = null,
    private val ssdp: SsdpSearch? = null,
) : TvDiscovery {

    private val client: OkHttpClient = client ?: OkHttpClient.Builder()
        .connectTimeout(700, TimeUnit.MILLISECONDS)
        .readTimeout(1500, TimeUnit.MILLISECONDS)
        .callTimeout(2500, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    override suspend fun discover(): DiscoveryResult {
        val subnet = localNetwork.wifiAddress() ?: return DiscoveryResult.NotOnWifi
        val limit = Semaphore(parallelism)
        val tvs = coroutineScope {
            val announced = async { runCatching { ssdp?.search(subnet) }.getOrNull().orEmpty() }
            val scannedHosts = subnet.hosts()
            val scanned = scannedHosts.map { host -> async { limit.withPermit { deviceInfo(host) } } }.awaitAll()
            val extraHosts = announced.await() - scannedHosts.toSet() - subnet.hostAddress
            val extra = extraHosts.map { host -> async { limit.withPermit { deviceInfo(host) } } }.awaitAll()
            (scanned + extra).filterNotNull()
        }
        return DiscoveryResult.Found(subnet.label, tvs.distinctBy { it.id ?: it.host })
    }

    override suspend fun deviceInfo(host: String): TvDeviceInfo? = withContext(Dispatchers.IO) {
        runCatching {
            client.newCall(Request.Builder().url(SamsungTvMessages.deviceInfoUrl(host, infoPort)).build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                SamsungTvMessages.parseDeviceInfo(host, response.body.string())
            }
        }.getOrNull()
    }
}
