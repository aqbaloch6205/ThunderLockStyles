package com.thunder.lockstyles.data.source.weather

import com.thunder.lockstyles.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal object HttpJson {

    private const val TIMEOUT_MS = 15_000
    private val USER_AGENT = "ThunderLockStyles/${BuildConfig.VERSION_NAME} github.com/Mahmud0808/XMorphClock (ported as Thunder Lock Styles)"

    suspend fun get(url: String): JSONObject? = read(url)?.let { runCatching { JSONObject(it) }.getOrNull() }

    suspend fun getArray(url: String): JSONArray? = read(url)?.let { runCatching { JSONArray(it) }.getOrNull() }

    private suspend fun read(url: String): String? = withContext(Dispatchers.IO) {
        val connection = runCatching { URL(url).openConnection() as HttpURLConnection }.getOrNull() ?: return@withContext null
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode !in 200..299) return@withContext null
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
