package com.beyvideoassist

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Asks GitHub for the latest release. Nothing about the user or their videos is sent:
 * it is a plain anonymous request to the public releases API.
 */
object UpdateChecker {

    private const val LATEST_API = "https://api.github.com/repos/giovannidad/BeyVideoAssist/releases/latest"
    private const val RELEASES_PAGE = "https://github.com/giovannidad/BeyVideoAssist/releases/latest"

    /** [apkUrl] is the APK to download and install; [pageUrl] the release page (fallback). */
    data class Update(val version: String, val apkUrl: String?, val pageUrl: String)

    suspend fun check(currentVersion: String): Update? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "BeyVideoAssist")
            }
            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val latest = json.getString("tag_name").removePrefix("v")
                if (!isNewer(latest, currentVersion)) return@runCatching null
                val page = json.optString("html_url", RELEASES_PAGE)
                var apk: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk")) {
                            apk = a.optString("browser_download_url").ifEmpty { null }
                            break
                        }
                    }
                }
                Update(latest, apk, page)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /** true if [a] is a higher version than [b] (dotted numbers, e.g. 0.10.1 > 0.9.3). */
    fun isNewer(a: String, b: String): Boolean {
        fun parts(v: String) = v.trim().split('.', '-').map { it.toIntOrNull() ?: 0 }
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
