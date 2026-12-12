package com.example.samsungremote.network

import android.content.Context
import androidx.core.content.edit

/** Remembers the paired TV between app launches. */
interface TvConnectionStore {
    /** Last known IP address. It can change (DHCP); [tvId] and [wifiMac] identify the TV itself. */
    var host: String?
    var tvId: String?
    var tvName: String?
    /** Used to wake the TV over Wi-Fi. */
    var wifiMac: String?
    /** Access token the TV hands out after the user presses Allow. */
    var token: String?
    /** SHA-256 of the TV's TLS certificate, pinned on first successful connection. */
    var certificatePin: String?

    fun clear() {
        host = null
        tvId = null
        tvName = null
        wifiMac = null
        token = null
        certificatePin = null
    }
}

class SharedPreferencesTvConnectionStore(context: Context) : TvConnectionStore {
    private val prefs = context.applicationContext.getSharedPreferences("tv_connection", Context.MODE_PRIVATE)

    private fun string(key: String) = object {
        operator fun getValue(thisRef: Any?, property: Any?): String? = prefs.getString(key, null)
        operator fun setValue(thisRef: Any?, property: Any?, value: String?) = prefs.edit { putString(key, value) }
    }

    override var host: String? by string("host")
    override var tvId: String? by string("tv_id")
    override var tvName: String? by string("tv_name")
    override var wifiMac: String? by string("wifi_mac")
    override var token: String? by string("token")
    override var certificatePin: String? by string("certificate_pin")
}
