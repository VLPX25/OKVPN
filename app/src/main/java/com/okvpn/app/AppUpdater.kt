package com.okvpn.app

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class UpdateInfo(val versionName: String, val versionCode: Int, val apkUrl: String, val notes: String)

object AppUpdater {
    private val client = OkHttpClient()

    fun checkForUpdate(): UpdateInfo? {
        return try {
            val apiUrl = String(android.util.Base64.decode("aHR0cHM6Ly9hcGkuZ2l0aHViLmNvbS9yZXBvcy9WTFBYMjUvT0tWUE4vcmVsZWFzZXMvbGF0ZXN0", android.util.Base64.DEFAULT))
            val req = Request.Builder().url(apiUrl).header("Accept", "application/vnd.github+json").build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val json = JSONObject(res.body!!.string())
                val tag = json.getString("tag_name") // es. v1.4-12
                val remoteCode = tag.substringAfterLast("-", "0").toIntOrNull()?.plus(100) ?: 0
                val assets = json.getJSONArray("assets")
                var apkUrl = ""
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.getString("name").endsWith(".apk")) {
                        apkUrl = asset.getString("browser_download_url")
                        break
                    }
                }
                if (apkUrl.isNotEmpty() && remoteCode > BuildConfig.VERSION_CODE) {
                    UpdateInfo(tag, remoteCode, apkUrl, json.optString("body", "Security & stability update"))
                } else null
            }
        } catch (_: Exception) { null }
    }

    fun downloadAndInstall(context: Context, apkUrl: String, onProgress: (Float) -> Unit) {
        val req = Request.Builder().url(apkUrl).build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("Download error (${res.code})")
            val body = res.body ?: throw Exception("Empty file")
            val total = body.contentLength()
            val outFile = File(context.cacheDir, "OKVPN-update.apk")
            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(8192)
                    var downloaded = 0L
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0) onProgress(downloaded.toFloat() / total.toFloat())
                    }
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
