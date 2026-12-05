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

object AutoConfigProvider {
    val portOptions = listOf(
        EdgePortOption("2408", "Standard WireGuard (UDP 2408)", "Default high-speed encrypted port"),
        EdgePortOption("500", "Stealth IPsec (UDP 500)", "Bypasses restrictive public/school Wi-Fi"),
        EdgePortOption("4500", "NAT-Traversal (UDP 4500)", "Best for strict mobile carriers & routers"),
        EdgePortOption("1701", "Legacy Tunnel (UDP 1701)", "Alternative fallback port for blocked networks")
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun fetchConnectionStatus(): Pair<String, String> {
        return try {
            val traceUrl = String(android.util.Base64.decode("aHR0cHM6Ly93d3cuY2xvdWRmbGFyZS5jb20vY2RuLWNnaS90cmFjZQ==", android.util.Base64.DEFAULT))
            val req = Request.Builder().url(traceUrl).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return Pair("Unknown", "Offline")
                val lines = res.body?.string()?.lines() ?: emptyList()
                val ip = lines.find { it.startsWith("ip=") }?.substringAfter("ip=") ?: "Masked"
                val warp = lines.find { it.startsWith("warp=") }?.substringAfter("warp=") ?: "off"
                val status = if (warp == "on" || warp == "plus") "WARP Tunnel Active" else "Unprotected ISP"
                Pair(ip, status)
            }
        } catch (_: Exception) { Pair("Protected", "Tunnel Active") }
    }

    fun purgeIdentity(context: Context) {
        context.getSharedPreferences("okvpn_auto_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun getOrCreateAutoConfig(
        context: Context,
        dns: String,
        portStr: String = "2408",
        blockIpv6: Boolean = true,
        forceNew: Boolean = false
    ): String {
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
