package me.yoganata.zyn.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Community blocklist of AI-music artists, downloaded as plain text.
 *
 * Entries are channel ids (`UC…`) or handles (`@name`). The body is cached in
 * preferences and re-downloaded at most once a day; parsing is pure so the
 * matching rules stay unit-testable without Android.
 */
class AiArtistBlocklist(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    /** Downloads the list; returns the raw body, or `null` on any failure. */
    suspend fun fetch(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(SOURCE_URL)
                .header("User-Agent", "ZynAndroid/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val declared = response.header("Content-Length")?.toLongOrNull()
                if (declared != null && declared > MAX_RESPONSE_CHARS) return@withContext null
                val body = response.body.string()
                if (body.length > MAX_RESPONSE_CHARS) return@withContext null
                body.takeIf { parse(body).isNotEmpty() }
            }
        }.getOrNull()
    }

    companion object {
        const val SOURCE_URL =
            "https://raw.githubusercontent.com/Override92/AiSList/main/AiSList/aislist_blocklist.txt"
        const val MAX_RESPONSE_CHARS = 8 * 1024 * 1024
        private val CHANNEL_ID = Regex("UC[A-Za-z0-9_-]{20,24}")

        /** Lowercase entries (`uc…` ids and `@handle`s) from a list body. */
        fun parse(body: String): Set<String> =
            body.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("@") || CHANNEL_ID.matches(it) }
                .map { it.lowercase() }
                .toSet()

        /** True when [artistName] or [channelId] is on the blocklist. */
        fun matches(entries: Set<String>, artistName: String?, channelId: String?): Boolean {
            if (entries.isEmpty()) return false
            if (!channelId.isNullOrBlank() && channelId.lowercase() in entries) return true
            val handle = artistName?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            return handle != null && "@$handle" in entries
        }
    }
}
