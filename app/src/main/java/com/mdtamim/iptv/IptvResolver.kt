package com.mdtamim.iptv

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object IptvResolver {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private const val UA = "Mozilla/5.0 (Linux; Android 10; SmartTV) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"

    fun isOnHomeWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun fetchAllChannels(): List<Channel> {
        val result = mutableListOf<Channel>()
        try {
            val req = Request.Builder().url("http://iptvidn.com/")
                .header("User-Agent", UA).header("Referer", "http://iptvidn.com/").build()
            client.newCall(req).execute().use { resp ->
                val html = resp.body?.string() ?: return emptyList()
                val seen = mutableSetOf<String>()
                Regex("""play\.php\?stream=([^"'&<>\s]+)""").findAll(html).forEach { m ->
                    val id = m.groupValues[1].trim()
                    if (id.isNotEmpty() && seen.add(id)) result.add(Channel(id, id, "ALL CHANNEL"))
                }
            }
        } catch (e: Exception) {}
        return result
    }

    fun resolveStream(streamId: String): String? {
        return try {
            val req = Request.Builder().url("http://iptvidn.com/play.php?stream=$streamId")
                .header("User-Agent", UA).header("Referer", "http://iptvidn.com/").build()
            client.newCall(req).execute().use { resp ->
                val html = resp.body?.string() ?: return null
                val direct = Regex("""https?://[^"'\s]+\.m3u8\?token=[^"'\s]+""").find(html)?.value
                if (!direct.isNullOrEmpty()) return direct
                val token = Regex("""embed\.html\?token=([^&"'\s]+)""").find(html)?.groupValues?.get(1)
                    ?: Regex("""token=([a-zA-Z0-9_-]+)""").find(html)?.groupValues?.get(1)
                if (token.isNullOrEmpty()) return null
                "http://103.89.248.30:8082/$streamId/index.fmp4.m3u8?token=$token"
            }
        } catch (e: Exception) { null }
    }
}
