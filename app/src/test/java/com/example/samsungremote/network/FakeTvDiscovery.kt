package com.example.samsungremote.network

class FakeTvDiscovery(
    var result: DiscoveryResult = DiscoveryResult.Found("192.168.0.x", emptyList()),
) : TvDiscovery {
    var discoverCalls = 0

    override suspend fun discover(): DiscoveryResult {
        discoverCalls++
        return result
    }

    override suspend fun deviceInfo(host: String): TvDeviceInfo? =
        (result as? DiscoveryResult.Found)?.tvs?.firstOrNull { it.host == host }
}
