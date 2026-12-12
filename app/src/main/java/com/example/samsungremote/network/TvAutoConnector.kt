package com.example.samsungremote.network

import com.example.samsungremote.remote.RemoteError
import com.example.samsungremote.remote.RemoteResult

/**
 * Connects to the TV without the user typing an IP address.
 *
 * 1. Try the remembered address.
 * 2. Otherwise scan the phone's Wi-Fi network. Prefer the remembered TV (matched by its id or
 *    MAC address, so a changed IP is handled); if there's no remembered TV and exactly one TV
 *    is found, use it.
 */
class TvAutoConnector(
    private val wifi: WifiTvRemote,
    private val discovery: TvDiscovery,
    private val store: TvConnectionStore,
) {
    sealed interface Result {
        data class Connected(val tv: TvDeviceInfo) : Result
        /** Several TVs and none of them is the remembered one: the user has to pick. */
        data class ChooseTv(val network: String, val tvs: List<TvDeviceInfo>) : Result
        data class Failed(val error: RemoteError) : Result
    }

    suspend fun autoConnect(): Result {
        store.host?.let { host ->
            if (wifi.connectionState.value.isConnected || wifi.connect(host) is RemoteResult.Success) {
                return Result.Connected(rememberIdentity(host))
            }
        }

        val found = when (val result = discovery.discover()) {
            DiscoveryResult.NotOnWifi -> return Result.Failed(RemoteError.NotOnWifi)
            is DiscoveryResult.Found -> result
        }
        val remembered = found.tvs.firstOrNull { isRemembered(it) }
        val target = remembered ?: found.tvs.singleOrNull().takeIf { store.tvId == null && store.wifiMac == null }
        return when {
            target != null -> connectTo(target)
            found.tvs.isEmpty() -> Result.Failed(RemoteError.NoTvFound(found.network))
            else -> Result.ChooseTv(found.network, found.tvs)
        }
    }

    /** Tries only the remembered address, without scanning. Used while a TV is waking up. */
    suspend fun reconnect(): Boolean {
        val host = store.host ?: return false
        return wifi.connectionState.value.isConnected || wifi.connect(host) is RemoteResult.Success
    }

    /** Connects to a TV found by discovery (or typed in). A different TV than before starts fresh. */
    suspend fun connectTo(tv: TvDeviceInfo): Result {
        if (!isRemembered(tv)) {
            wifi.forget() // drops the old TV's token and certificate pin
        }
        store.tvId = tv.id
        store.tvName = tv.name
        store.wifiMac = tv.wifiMac
        return when (val result = wifi.connect(tv.host)) {
            RemoteResult.Success -> Result.Connected(tv)
            is RemoteResult.Failure -> Result.Failed(result.error)
        }
    }

    /** Connects to an address typed by the user, after checking there's a Samsung TV there. */
    suspend fun connectToAddress(input: String): Result {
        val host = TvAddress.normalize(input) ?: return Result.Failed(RemoteError.InvalidTvAddress(input))
        val tv = discovery.deviceInfo(host) ?: return Result.Failed(RemoteError.NoTvAtAddress(host))
        return connectTo(tv)
    }

    private fun isRemembered(tv: TvDeviceInfo): Boolean =
        (tv.id != null && tv.id == store.tvId) || (tv.wifiMac != null && tv.wifiMac.equals(store.wifiMac, ignoreCase = true))

    /**
     * Makes sure the TV's id, name and MAC are saved (older pairings only stored the address).
     * They are what finds the TV again after an IP change, and what wakes it up.
     */
    private suspend fun rememberIdentity(host: String): TvDeviceInfo {
        if (store.tvId == null || store.wifiMac == null || store.tvName == null) {
            discovery.deviceInfo(host)?.let { info ->
                store.tvId = store.tvId ?: info.id
                store.wifiMac = store.wifiMac ?: info.wifiMac
                store.tvName = store.tvName ?: info.name
            }
        }
        return TvDeviceInfo(host = host, id = store.tvId, name = store.tvName ?: "Samsung TV", model = null, wifiMac = store.wifiMac)
    }
}
