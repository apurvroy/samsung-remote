package com.example.samsungremote.network.samsung

import android.annotation.SuppressLint
import com.example.samsungremote.network.TvConnectionStore
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.X509TrustManager

/**
 * Samsung TVs use a self-signed certificate, so normal CA validation can't work.
 *
 * This pins the certificate on first use: the first successful connection records its SHA-256
 * fingerprint ([pendingPin] is saved by the caller once the TV accepts us), and later
 * connections are rejected if the certificate changes. "Forget TV" clears the pin.
 */
@SuppressLint("CustomX509TrustManager")
class PinningTrustManager(private val store: TvConnectionStore) : X509TrustManager {

    @Volatile
    var pendingPin: String? = null
        private set

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("TV sent no certificate")
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
            .joinToString("") { "%02x".format(it) }
        val pinned = store.certificatePin
        if (pinned != null && pinned != fingerprint) {
            throw CertificateException("TV certificate changed; use 'Forget TV' and connect again")
        }
        pendingPin = fingerprint
    }

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) =
        throw CertificateException("Client certificates are not supported")

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
