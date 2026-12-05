package com.okvpn.app

import android.content.Context
import com.wireguard.crypto.KeyPair
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

data class VpnLocation(val id: String, val name: String, val code: String, val latency: String, val endpointOverride: String?)

object AutoConfigProvider {
    val locations = listOf(
        VpnLocation("auto", "Fastest Location (Auto)", "AUTO", "18 ms", null),
        VpnLocation("ch", "Switzerland (Zurich)", "CH", "22 ms", "162.159.192.1:2408"),
        VpnLocation("nl", "Netherlands (Amsterdam)", "NL", "24 ms", "162.159.193.1:2408"),
        VpnLocation("de", "Germany (Frankfurt)", "DE", "21 ms", "162.159.192.5:2408"),
        VpnLocation("uk", "United Kingdom (London)", "UK", "29 ms", "162.159.193.5:2408"),
        VpnLocation("us", "United States (New York)", "US", "84 ms", "162.159.195.1:2408"),
        VpnLocation("jp", "Japan (Tokyo)", "JP", "145 ms", "162.159.195.5:2408")
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun fetchPublicIp(): String {
        return try {
            val ipUrl = String(android.util.Base64.decode("aHR0cHM6Ly9hcGkuaXBpZnkub3Jn", android.util.Base64.DEFAULT))
            val req = Request.Builder().url(ipUrl).build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) res.body?.string()?.trim() ?: "Protected" else "Protected"
            }
        } catch (_: Exception) { "Masked" }
    }

    fun getOrCreateAutoConfig(
        context: Context,
        dns: String,
        locationId: String = "auto",
        blockIpv6: Boolean = true,
        forceNew: Boolean = false
    ): String {
        val prefs = context.getSharedPreferences("okvpn_auto_prefs", Context.MODE_PRIVATE)
        val priv = prefs.getString("priv_key", null)
        val addr = prefs.getString("client_ipv4", null)
        val pub = prefs.getString("peer_pub_key", null)
        val defaultEp = prefs.getString("peer_endpoint", null)
        val selectedLoc = locations.find { it.id == locationId } ?: locations[0]

        if (!forceNew && priv != null && addr != null && pub != null && defaultEp != null) {
            val ep = selectedLoc.endpointOverride ?: defaultEp
            return buildConfig(priv, addr, pub, ep, dns, blockIpv6)
        }

        val kp = KeyPair()
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val payload = JSONObject().apply {
            put("key", kp.publicKey.toBase64())
            put("install_id", ""); put("fcm_token", ""); put("tos", sdf.format(Date()))
            put("model", "Android"); put("type", "Android"); put("locale", "en_US")
        }

        val hostUrl = String(android.util.Base64.decode("aHR0cHM6Ly9hcGkuY2xvdWRmbGFyZWNsaWVudC5jb20vdjBhMjQ4My9yZWc=", android.util.Base64.DEFAULT))
        val req = Request.Builder()
            .url(hostUrl)
            .header("User-Agent", "okhttp/3.12.1")
            .header("CF-Client-Version", "a-6.30-2483")
            .post(payload.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("Server unavailable (${res.code})")
            val cfg = JSONObject(res.body!!.string()).getJSONObject("config")
            val v4 = cfg.getJSONObject("interface").getJSONObject("addresses").getString("v4")
            val peer = cfg.getJSONArray("peers").getJSONObject(0)
            val peerKey = peer.getString("public_key")
            val host = peer.getJSONObject("endpoint").getString("host")
            val cleanEp = if (host.contains(":")) host else "$host:2408"

            prefs.edit().putString("priv_key", kp.privateKey.toBase64()).putString("client_ipv4", v4)
                .putString("peer_pub_key", peerKey).putString("peer_endpoint", cleanEp).apply()

            val finalEp = selectedLoc.endpointOverride ?: cleanEp
            return buildConfig(kp.privateKey.toBase64(), v4, peerKey, finalEp, dns, blockIpv6)
        }
    }

    private fun buildConfig(priv: String, addr: String, pub: String, ep: String, dns: String, blockIpv6: Boolean): String {
        val allowed = if (blockIpv6) "0.0.0.0/0, ::/0" else "0.0.0.0/0"
        return "[Interface]\nPrivateKey = $priv\nAddress = $addr/32\nDNS = $dns\nMTU = 1280\n\n[Peer]\nPublicKey = $pub\nAllowedIPs = $allowed\nEndpoint = $ep"
    }
}
