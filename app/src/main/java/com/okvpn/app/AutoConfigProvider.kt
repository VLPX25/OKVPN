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

object AutoConfigProvider {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).build()

    fun getOrCreateAutoConfig(context: Context, dns: String, forceNew: Boolean = false): String {
        val prefs = context.getSharedPreferences("okvpn_auto_prefs", Context.MODE_PRIVATE)
        val priv = prefs.getString("priv_key", null)
        val addr = prefs.getString("client_ipv4", null)
        val pub = prefs.getString("peer_pub_key", null)
        val ep = prefs.getString("peer_endpoint", null)

        if (!forceNew && priv != null && addr != null && pub != null && ep != null) {
            return buildConfig(priv, addr, pub, ep, dns)
        }

        val kp = KeyPair()
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val payload = JSONObject().apply {
            put("key", kp.publicKey.toBase64())
            put("install_id", ""); put("fcm_token", ""); put("tos", sdf.format(Date()))
            put("model", "Android"); put("type", "Android"); put("locale", "en_US")
        }

        val req = Request.Builder()
            .url("https://cloudflareclient.com")
            .header("User-Agent", "okhttp/3.12.1")
            .post(payload.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()

        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("Errore server (${res.code})")
            val cfg = JSONObject(res.body!!.string()).getJSONObject("config")
            val v4 = cfg.getJSONObject("interface").getJSONObject("addresses").getString("v4")
            val peer = cfg.getJSONArray("peers").getJSONObject(0)
            val peerKey = peer.getString("public_key")
            val host = peer.getJSONObject("endpoint").getString("host")
            val cleanEp = if (host.contains(":")) host else "$host:2408"

            prefs.edit().putString("priv_key", kp.privateKey.toBase64()).putString("client_ipv4", v4)
                .putString("peer_pub_key", peerKey).putString("peer_endpoint", cleanEp).apply()

            return buildConfig(kp.privateKey.toBase64(), v4, peerKey, cleanEp, dns)
        }
    }

    private fun buildConfig(priv: String, addr: String, pub: String, ep: String, dns: String) =
        "[Interface]\nPrivateKey = $priv\nAddress = $addr/32\nDNS = $dns\nMTU = 1280\n\n[Peer]\nPublicKey = $pub\nAllowedIPs = 0.0.0.0/0\nEndpoint = $ep"
}
