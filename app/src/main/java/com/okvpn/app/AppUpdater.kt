package com.okvpn.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class UpdateInfo(val versionName: String, val versionCode: Int, val redirectUrl: String)

object AppUpdater {
    private val client = OkHttpClient()

    fun getWebsiteUrl(): String {
        return String(android.util.Base64.decode("aHR0cHM6Ly9naXRodWIuY29tL1ZMUFgyNS9PS1ZQTi9yZWxlYXNlcy9sYXRlc3Q=", android.util.Base64.DEFAULT))
    }

    fun checkForUpdate(): UpdateInfo? {
        return try {
            val apiUrl = String(android.util.Base64.decode("aHR0cHM6Ly9hcGkuZ2l0aHViLmNvbS9yZXBvcy9WTFBYMjUvT0tWUE4vcmVsZWFzZXMvbGF0ZXN0", android.util.Base64.DEFAULT))
            val req = Request.Builder().url(apiUrl).header("Accept", "application/vnd.github+json").build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val json = JSONObject(res.body!!.string())
                val tag = json.getString("tag_name")
                val remoteCode = tag.substringAfterLast("-", "0").toIntOrNull()?.plus(100) ?: 0
                if (remoteCode > BuildConfig.VERSION_CODE) {
                    UpdateInfo(tag, remoteCode, getWebsiteUrl())
                } else null
            }
        } catch (_: Exception) { null }
    }

    fun openWebsiteForUpdate(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
