package me.yoganata.zyn.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.yoganata.zyn.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Update checker based on the static `version.json` asset of the latest GitHub
 * release. The static asset avoids GitHub API rate limits and needs no token.
 */
class UpdateChecker {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * Returns [UpdateInfo] when a newer version exists, or `null` when already
     * up to date. A missing release (HTTP 404) is also treated as up to date so
     * the app stays quiet before the first release.
     */
    suspend fun fetchLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(versionUrl())
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 404) return@withContext null
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            parseVersionJson(response.body.string(), BuildConfig.VERSION_CODE)
        }
    }

    companion object {
        private const val DEFAULT_APK = "zyn-music.apk"
        private val APK_NAME = Regex("[A-Za-z0-9._-]{1,80}")
        private val SHA256 = Regex("[a-f0-9]{64}")

        /** Latest-release asset base URL; the repo name comes from BuildConfig. */
        val BASE_URL = "https://github.com/${BuildConfig.UPDATE_REPO}/releases/latest/download/"

        fun versionUrl(): String = BASE_URL + "version.json"

        fun assetUrl(name: String): String = BASE_URL + name

        /**
         * Pure parser so release metadata can be tested without the network.
         * Returns `null` when the JSON version is not newer.
         */
        internal fun parseVersionJson(raw: String, currentVersionCode: Int): UpdateInfo? {
            val json = JSONObject(raw)
            val versionCode = json.optInt("versionCode", -1)
            if (versionCode <= 0) throw IOException("invalid versionCode")
            if (versionCode <= currentVersionCode) return null

            val versionName = json.optString("versionName").trim()
            val apkName = json.optString("apk", DEFAULT_APK).trim()
            val sha256 = json.optString("sha256").trim().lowercase(Locale.ROOT)
            val notes = json.optString("notes").trim()

            if (versionName.isEmpty()) throw IOException("empty versionName")
            if (!APK_NAME.matches(apkName)) throw IOException("invalid APK name")
            if (!SHA256.matches(sha256)) throw IOException("invalid sha256")

            return UpdateInfo(
                versionCode = versionCode,
                versionName = versionName,
                apkName = apkName,
                sha256 = sha256,
                notes = notes
            )
        }
    }
}
