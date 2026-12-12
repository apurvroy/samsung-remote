package com.example.samsungremote.network

class InMemoryTvConnectionStore(
    override var host: String? = null,
    override var tvId: String? = null,
    override var tvName: String? = null,
    override var wifiMac: String? = null,
    override var token: String? = null,
    override var certificatePin: String? = null,
) : TvConnectionStore
