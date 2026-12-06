package me.yoganata.zyn.data.local

import android.app.ActivityManager
import android.content.Context
import me.yoganata.zyn.data.model.DiscoveryLevel
import org.json.JSONArray
import java.util.Locale

/**
 * How playback moves from one queue entry to the next.
 */
enum class TransitionMode {
    /**
     * Queues the next track in ExoPlayer shortly before the current one ends,
     * so automatic track changes have no silence between them. Manual skips
     * stay instant. Still one ExoPlayer, so RAM stays low.
     */
    GAPLESS,

    /**
     * Overlaps the end of the current track with the start of the next one in
     * a second ExoPlayer. Both decoders are active for the overlap, so this is
     * the heaviest mode and is discouraged on low-RAM devices.
     */
    CROSSFADE,

    /** Fades volume down and up over ~1.5 seconds around a manual switch. */
    FADE,

    /** Direct switch with no volume ramp. */
    DIRECT
}

/**
 * Streaming audio bitrate target.
 *
 * These three levels follow the Settings design (Low / Normal / High).
 * The format selector in [me.yoganata.zyn.data.remote.InnerTubeParser] picks the
 * closest available format, so a server without 256 kbps still uses the best
 * format below the target.
 */
enum class AudioQuality(val targetBps: Int) {
    LOW(64_000),
    NORMAL(128_000),
    HIGH(256_000)
}

/**
 * Album cover decode quality. [maxDecodePx] caps the longest bitmap side decoded
 * by Coil so RAM does not spike on 2–3 GB devices.
 */
enum class CoverQuality(val maxDecodePx: Int) {
    LOW(160),
    MEDIUM(320),
    HIGH(544)
}

/**
 * App display language.
 *
 * A fresh install follows the device: Indonesian devices start in Indonesian
 * and every other locale starts in English, so the UI and the catalog use the
 * same language. The choice is saved once the user changes it in Settings.
 */
enum class AppLanguage(val code: String) {
    INDONESIAN("id"),
    ENGLISH("en");

    companion object {
        /** Indonesian devices start in Indonesian; every other locale starts in English. */
        fun fromDeviceLocale(locale: Locale = Locale.getDefault()): AppLanguage =
            if (locale.language == "id" || locale.language == "in") {
                INDONESIAN
            } else {
                ENGLISH
            }
    }
}

/**
 * App settings storage based on [android.content.SharedPreferences] so it adds
 * no DataStore/Protobuf library overhead.
 *
 * @param context Application context.
 */
class AppPreferences(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** True on devices with 3 GB RAM or less, or when Android marks the device low-RAM. */
    val isLowRamDevice: Boolean by lazy {
        runCatching {
            val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(info)
            manager.isLowRamDevice || info.totalMem <= LITE_MODE_MAX_RAM_BYTES
        }.getOrDefault(false)
    }

    private val defaultLiteMode: Boolean
        get() = isLowRamDevice

    /** Lite mode: smaller image decode, animations off, reduced prefetching. */
    var liteMode: Boolean
        get() = prefs.getBoolean(KEY_LITE_MODE, defaultLiteMode)
        set(value) = prefs.edit().putBoolean(KEY_LITE_MODE, value).apply()

    /** Smooth UI animations (player transitions, progress waves). */
    var animationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANIMATIONS, !defaultLiteMode)
        set(value) = prefs.edit().putBoolean(KEY_ANIMATIONS, value).apply()

    /** Album cover decode quality. */
    var coverQuality: CoverQuality
        get() = runCatching {
            CoverQuality.valueOf(
                prefs.getString(KEY_COVER_QUALITY, CoverQuality.MEDIUM.name)!!
            )
        }.getOrDefault(CoverQuality.MEDIUM)
        set(value) = prefs.edit().putString(KEY_COVER_QUALITY, value.name).apply()

    /** Active track transition mode (default: [TransitionMode.GAPLESS]). */
    var transitionMode: TransitionMode
        get() = runCatching {
            TransitionMode.valueOf(prefs.getString(KEY_TRANSITION, TransitionMode.GAPLESS.name)!!)
        }.getOrDefault(TransitionMode.GAPLESS)
        set(value) = prefs.edit().putString(KEY_TRANSITION, value.name).apply()

    /** Streaming bitrate target (default: [AudioQuality.NORMAL]). */
    var audioQuality: AudioQuality
        get() = runCatching {
            AudioQuality.valueOf(prefs.getString(KEY_QUALITY, AudioQuality.NORMAL.name)!!)
        }.getOrDefault(AudioQuality.NORMAL)
        set(value) = prefs.edit().putString(KEY_QUALITY, value.name).apply()

    /**
     * App display language. Until the user picks one, it follows the device
     * locale; the saved choice wins afterwards.
     */
    var appLanguage: AppLanguage
        get() {
            val stored = prefs.getString(KEY_LANGUAGE, null) ?: return AppLanguage.fromDeviceLocale()
            return runCatching { AppLanguage.valueOf(stored) }
                .getOrDefault(AppLanguage.fromDeviceLocale())
        }
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value.name).apply()

    /** Local personalization (enabled by default). No data is sent to YouTube. */
    var personalizationEnabled: Boolean
        get() = prefs.getBoolean(KEY_PERSONALIZATION, true)
        set(value) = prefs.edit().putBoolean(KEY_PERSONALIZATION, value).apply()

    /** Recommendation exploration level (default [DiscoveryLevel.BALANCED]). */
    var discoveryLevel: DiscoveryLevel
        get() = runCatching {
            DiscoveryLevel.valueOf(
                prefs.getString(KEY_DISCOVERY, DiscoveryLevel.BALANCED.name)!!
            )
        }.getOrDefault(DiscoveryLevel.BALANCED)
        set(value) = prefs.edit().putString(KEY_DISCOVERY, value.name).apply()

    /** User-selected artists from onboarding; used as recommendation seeds. */
    var favoriteArtists: List<String>
        get() = runCatching {
            val raw = prefs.getString(KEY_FAVORITE_ARTISTS, null)
                ?: return@runCatching emptyList()
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val name = array.optString(index).trim()
                    if (name.isNotEmpty()) add(name)
                }
            }.distinct()
        }.getOrDefault(emptyList())
        set(value) = prefs.edit()
            .putString(KEY_FAVORITE_ARTISTS, JSONArray(value.distinct()).toString())
            .apply()

    /** True after the user completes or skips the initial artist picker. */
    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    /** Accent follows the system palette (Android 12+); lavender fallback on older versions. */
    var dynamicColorEnabled: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        set(value) = prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, value).apply()

    /** Highlight lyrics following the track position (karaoke). Enabled by default. */
    var karaokeEnabled: Boolean
        get() = prefs.getBoolean(KEY_KARAOKE, true)
        set(value) = prefs.edit().putBoolean(KEY_KARAOKE, value).apply()

    /** Last silent update check, epoch millis. */
    var lastUpdateCheckAt: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    /** Version the user already dismissed, so the silent check does not nag. */
    var dismissedUpdateVersion: String?
        get() = prefs.getString(KEY_DISMISSED_UPDATE, null)
        set(value) = prefs.edit().putString(KEY_DISMISSED_UPDATE, value).apply()

    companion object {
        private const val PREFS_NAME = "zyn_prefs"
        private const val KEY_TRANSITION = "transition_mode"
        private const val KEY_QUALITY = "audio_quality"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_LITE_MODE = "lite_mode"
        private const val KEY_ANIMATIONS = "animations_enabled"
        private const val KEY_COVER_QUALITY = "cover_quality"
        private const val KEY_PERSONALIZATION = "personalization_enabled"
        private const val KEY_DISCOVERY = "discovery_level"
        private const val KEY_FAVORITE_ARTISTS = "favorite_artists"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_KARAOKE = "karaoke_enabled"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_DISMISSED_UPDATE = "dismissed_update"

        /** RAM threshold for enabling lite mode by default. */
        private const val LITE_MODE_MAX_RAM_BYTES = 3L * 1024L * 1024L * 1024L
    }
}
