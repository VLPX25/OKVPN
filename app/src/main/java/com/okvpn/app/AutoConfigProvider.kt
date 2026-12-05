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

data class EdgePortOption(val id: String, val name: String, val desc: String)
data class GeoServer(val id: String, val country: String, val flag: String, val config: String)

object AutoConfigProvider {
    val portOptions = listOf(
        EdgePortOption("2408", "Standard WireGuard (UDP 2408)", "Default high-speed encrypted port"),
        EdgePortOption("500", "Stealth IPsec (UDP 500)", "Bypasses restrictive public/school Wi-Fi"),
        EdgePortOption("4500", "NAT-Traversal (UDP 4500)", "Best for strict mobile carriers & routers"),
        EdgePortOption("1701", "Legacy Tunnel (UDP 1701)", "Alternative fallback port for blocked networks")
    )

    val presetCountries = listOf(
        GeoServer("nl", "Netherlands (Amsterdam)", "NL", ""),
        GeoServer("us", "United States (New York)", "US", ""),
        GeoServer("jp", "Japan (Tokyo)", "JP", "")
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun fetchRemoteServers(): List<GeoServer> {
        return try {
            val rawUrl = String(android.util.Base64.decode("aHR0cHM6Ly9yYXcuZ2l0aHVidXNlcmNvbnRlbnQuY29tL1ZMUFgyNS9PS1ZQTi9tYWluL3NlcnZlcnMuanNvbg==", android.util.Base64.DEFAULT))
            val req = Request.Builder().url(rawUrl).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return presetCountries
                val arr = JSONObject(res.body!!.string()).getJSONArray("servers")
                val list = mutableListOf<GeoServer>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(GeoServer(o.getString("id"), o.getString("country"), o.getString("flag"), o.optString("config", "")))
                }
                if (list.isEmpty()) presetCountries else list
            }
        } catch (_: Exception) { presetCountries }
    }

    fun fetchConnectionStatus(): Pair<String, String> {
        return try {
            val ipUrl = String(android.util.Base64.decode("aHR0cHM6Ly9pcGFwaS5jby9qc29uLw==", android.util.Base64.DEFAULT))
            val req = Request.Builder().url(ipUrl).header("User-Agent", "OKVPN-Android").build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return Pair("Masked", "Tunnel Active")
                val json = JSONObject(res.body!!.string())
                val ip = json.optString("ip", "Masked")
                val country = json.optString("country_name", "Protected")
                val org = json.optString("org", "Encrypted")
                Pair("$ip ($country)", org)
            }
        } catch (_: Exception) { Pair("Protected", "Encrypted Tunnel") }
    }

    fun purgeIdentity(context: Context) {
        context.getSharedPreferences("okvpn_auto_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun getOrCreateAutoConfig(
        context: Context,
        dns: String,
        portStr: String = "2408",
        blockIpv6: Boolean = true,
        useGeoSpoof: Boolean = false,
        customWgConfig: String = "",
        forceNew: Boolean = false
    ): String {
        if (useGeoSpoof && customWgConfig.isNotBlank()) {
            return customWgConfig.trim()
        }

        val prefs = context.getSharedPreferences("okvpn_auto_prefs", Context.MODE_PRIVATE)
        val priv = prefs.getString("priv_key", null)
        val addr = prefs.getString("client_ipv4", null)
        val pub = prefs.getString("peer_pub_key", null)
        val defaultEp = prefs.getString("peer_endpoint", null)

        if (!forceNew && priv != null && addr != null && pub != null && defaultEp != null) {
            val hostOnly = defaultEp.substringBefore(":")
            return buildConfig(priv, addr, pub, "$hostOnly:$portStr", dns, blockIpv6)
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
            val host = peer.getJSONObject("endpoint").getString("host").substringBefore(":")
            val cleanEp = "$host:$portStr"

            prefs.edit().putString("priv_key", kp.privateKey.toBase64()).putString("client_ipv4", v4)
                .putString("peer_pub_key", peerKey).putString("peer_endpoint", cleanEp).apply()

            return buildConfig(kp.privateKey.toBase64(), v4, peerKey, cleanEp, dns, blockIpv6)
        }
    }

    private fun buildConfig(priv: String, addr: String, pub: String, ep: String, dns: String, blockIpv6: Boolean): String {
        val allowed = if (blockIpv6) "0.0.0.0/0, ::/0" else "0.0.0.0/0"
        return "[Interface]\nPrivateKey = $priv\nAddress = $addr/32\nDNS = $dns\nMTU = 1280\n\n[Peer]\nPublicKey = $pub\nAllowedIPs = $allowed\nEndpoint = $ep"
    }
}
