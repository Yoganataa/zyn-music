package me.yoganata.zyn.data.local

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
 * Player artwork treatment. [FULL_BLEED] runs the cover edge to edge under the
 * header and fades it into the page tint; [CARD] keeps the rounded square.
 * Both share the same player chrome, so this never forks the screen.
 */
enum class PlayerLayout {
    FULL_BLEED,
    CARD
}

/**
 * Artist page header treatment. [BANNER] shows YouTube's 12:5 artist image
 * edge to edge under the floating bar; [COMPACT] keeps the circular avatar so
 * the top songs start higher. Both share the same actions and shelves.
 */
enum class ArtistPageLayout {
    BANNER,
    COMPACT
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

    /** Once-per-process hardware budget; no prefs key and no migration. */
    val deviceProfile: DeviceProfile by lazy { DeviceProfile.detect(appContext) }

    /** Last song shown in the home screen widget so it paints before the service connects. */
    var widgetTitle: String
        get() = prefs.getString(KEY_WIDGET_TITLE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_WIDGET_TITLE, value).apply()

    var widgetArtist: String
        get() = prefs.getString(KEY_WIDGET_ARTIST, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_WIDGET_ARTIST, value).apply()

    var widgetArtwork: String
        get() = prefs.getString(KEY_WIDGET_ARTWORK, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_WIDGET_ARTWORK, value).apply()

    var widgetPlaying: Boolean
        get() = prefs.getBoolean(KEY_WIDGET_PLAYING, false)
        set(value) = prefs.edit().putBoolean(KEY_WIDGET_PLAYING, value).apply()

    /** One write for a widget refresh instead of four preference edits. */
    fun saveWidgetSnapshot(
        title: String,
        artist: String,
        artwork: String,
        playing: Boolean
    ) {
        prefs.edit()
            .putString(KEY_WIDGET_TITLE, title)
            .putString(KEY_WIDGET_ARTIST, artist)
            .putString(KEY_WIDGET_ARTWORK, artwork)
            .putBoolean(KEY_WIDGET_PLAYING, playing)
            .apply()
    }

    /** True on the Low tier or when Android marks the device low-RAM. */
    val isLowRamDevice: Boolean
        get() = deviceProfile.tier == DeviceTier.LOW

    private val defaultLiteMode: Boolean
        get() = deviceProfile.liteByDefault

    /** Lite mode: smaller image decode, reduced prefetching, and shorter motion. */
    var liteMode: Boolean
        get() = prefs.getBoolean(KEY_LITE_MODE, defaultLiteMode)
        set(value) = prefs.edit().putBoolean(KEY_LITE_MODE, value).apply()

    /** Smooth UI animations (player transitions, progress waves). */
    var animationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANIMATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_ANIMATIONS, value).apply()

    /** Album cover decode quality, defaulting to the detected device budget. */
    var coverQuality: CoverQuality
        get() {
            val stored = prefs.getString(KEY_COVER_QUALITY, null)
                ?: return deviceProfile.defaultCoverQuality
            return runCatching { CoverQuality.valueOf(stored) }
                .getOrDefault(deviceProfile.defaultCoverQuality)
        }
        set(value) = prefs.edit().putString(KEY_COVER_QUALITY, value.name).apply()

    /** Player artwork treatment (default: full-bleed). */
    var playerLayout: PlayerLayout
        get() = runCatching {
            PlayerLayout.valueOf(
                prefs.getString(KEY_PLAYER_LAYOUT, PlayerLayout.FULL_BLEED.name)!!
            )
        }.getOrDefault(PlayerLayout.FULL_BLEED)
        set(value) = prefs.edit().putString(KEY_PLAYER_LAYOUT, value.name).apply()

    /** Artist page header treatment (default: banner). */
    var artistPageLayout: ArtistPageLayout
        get() = runCatching {
            ArtistPageLayout.valueOf(
                prefs.getString(KEY_ARTIST_PAGE_LAYOUT, ArtistPageLayout.BANNER.name)!!
            )
        }.getOrDefault(ArtistPageLayout.BANNER)
        set(value) = prefs.edit().putString(KEY_ARTIST_PAGE_LAYOUT, value.name).apply()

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

    /** User-selected artists from setup; used as optional recommendation seeds. */
    var favoriteArtists: List<String>
        get() = readStringList(KEY_FAVORITE_ARTISTS)
        set(value) = writeStringList(KEY_FAVORITE_ARTISTS, value)

    /** User-selected genre ids from setup; used as optional recommendation seeds. */
    var favoriteGenres: List<String>
        get() = readStringList(KEY_FAVORITE_GENRES)
        set(value) = writeStringList(KEY_FAVORITE_GENRES, value)

    /** Last submitted searches, newest first; shown on the empty Explore screen. */
    var recentSearches: List<String>
        get() = readStringList(KEY_RECENT_SEARCHES)
        set(value) = writeStringList(KEY_RECENT_SEARCHES, value.take(8))

    /** True after the user completes the first-run device and setup flow. */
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

    /** Skip confirmed silent passages during playback. Off by default. */
    var skipSilenceEnabled: Boolean
        get() = prefs.getBoolean(KEY_SKIP_SILENCE, false)
        set(value) = prefs.edit().putBoolean(KEY_SKIP_SILENCE, value).apply()

    /** Hide tracks YouTube marks as explicit from lists and queues. */
    var hideExplicitContent: Boolean
        get() = prefs.getBoolean(KEY_HIDE_EXPLICIT, false)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_EXPLICIT, value).apply()

    /** Show only explicit tracks. Wins over [hideExplicitContent]. */
    var explicitOnlyContent: Boolean
        get() = prefs.getBoolean(KEY_EXPLICIT_ONLY, false)
        set(value) = prefs.edit().putBoolean(KEY_EXPLICIT_ONLY, value).apply()

    /** Base URL for the lyrics translation provider. Blank means OpenRouter. */
    var lyricsAiBaseUrl: String
        get() = prefs.getString(KEY_LYRICS_AI_BASE_URL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_LYRICS_AI_BASE_URL, value.trim()).apply()

    /** Model for the lyrics translation provider. */
    var lyricsAiModel: String
        get() = prefs.getString(KEY_LYRICS_AI_MODEL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_LYRICS_AI_MODEL, value.trim()).apply()

    /**
     * API key for the lyrics translation provider. Stored in the app-private
     * preferences file, never in a backup; cleared when the user removes it.
     */
    var lyricsAiApiKey: String
        get() = prefs.getString(KEY_LYRICS_AI_API_KEY, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_LYRICS_AI_API_KEY, value.trim()).apply()

    /** Lyrics display: original, translated, or romanized. */
    var lyricsDisplayMode: me.yoganata.zyn.data.model.LyricsDisplayMode
        get() = runCatching {
            me.yoganata.zyn.data.model.LyricsDisplayMode.valueOf(
                prefs.getString(
                    KEY_LYRICS_DISPLAY_MODE,
                    me.yoganata.zyn.data.model.LyricsDisplayMode.ORIGINAL.name
                )!!
            )
        }.getOrDefault(me.yoganata.zyn.data.model.LyricsDisplayMode.ORIGINAL)
        set(value) = prefs.edit().putString(KEY_LYRICS_DISPLAY_MODE, value.name).apply()

    /** Target language code for lyric translation, e.g. "id" or "en". */
    var lyricsTranslationLanguage: String
        get() = prefs.getString(KEY_LYRICS_TRANSLATION_LANGUAGE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_LYRICS_TRANSLATION_LANGUAGE, value.trim()).apply()

    /** Download liked songs automatically. Off by default. */
    var autoDownloadOnLike: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DOWNLOAD_ON_LIKE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD_ON_LIKE, value).apply()

    /** Download saved albums and playlists automatically. Off by default. */
    var autoDownloadSavedCollections: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DOWNLOAD_SAVED_COLLECTIONS, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD_SAVED_COLLECTIONS, value).apply()

    /** Hide tracks by artists on the community AI-artist blocklist. */
    var blockAiArtists: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_AI_ARTISTS, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_AI_ARTISTS, value).apply()

    /** Cached AI-artist blocklist body; parsed on demand, never parsed here. */
    var aiBlocklistCache: String
        get() = prefs.getString(KEY_AI_BLOCKLIST_CACHE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_AI_BLOCKLIST_CACHE, value).apply()

    /** Last successful AI blocklist refresh. */
    var aiBlocklistUpdatedAt: Long
        get() = prefs.getLong(KEY_AI_BLOCKLIST_UPDATED_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_AI_BLOCKLIST_UPDATED_AT, value).apply()

    /** True once the user has granted media access for the local library. */
    var localLibraryGranted: Boolean
        get() = prefs.getBoolean(KEY_LOCAL_LIBRARY_GRANTED, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCAL_LIBRARY_GRANTED, value).apply()

    /** Last silent update check, epoch millis. */
    var lastUpdateCheckAt: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    /** Version the user already dismissed, so the silent check does not nag. */
    var dismissedUpdateVersion: String?
        get() = prefs.getString(KEY_DISMISSED_UPDATE, null)
        set(value) = prefs.edit().putString(KEY_DISMISSED_UPDATE, value).apply()

    private fun readStringList(key: String): List<String> = runCatching {
        val raw = prefs.getString(key, null) ?: return@runCatching emptyList()
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val value = array.optString(index).trim()
                if (value.isNotEmpty()) add(value)
            }
        }.distinct()
    }.getOrDefault(emptyList())

    private fun writeStringList(key: String, values: List<String>) {
        prefs.edit()
            .putString(key, JSONArray(values.distinct()).toString())
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "zyn_prefs"
        private const val KEY_TRANSITION = "transition_mode"
        private const val KEY_QUALITY = "audio_quality"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_LITE_MODE = "lite_mode"
        private const val KEY_ANIMATIONS = "animations_enabled"
        private const val KEY_COVER_QUALITY = "cover_quality"
        private const val KEY_PLAYER_LAYOUT = "player_layout"
        private const val KEY_ARTIST_PAGE_LAYOUT = "artist_page_layout"
        private const val KEY_PERSONALIZATION = "personalization_enabled"
        private const val KEY_DISCOVERY = "discovery_level"
        private const val KEY_FAVORITE_ARTISTS = "favorite_artists"
        private const val KEY_FAVORITE_GENRES = "favorite_genres"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_KARAOKE = "karaoke_enabled"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_DISMISSED_UPDATE = "dismissed_update"
        private const val KEY_WIDGET_TITLE = "widget_title"
        private const val KEY_WIDGET_ARTIST = "widget_artist"
        private const val KEY_WIDGET_ARTWORK = "widget_artwork"
        private const val KEY_WIDGET_PLAYING = "widget_playing"
        private const val KEY_SKIP_SILENCE = "skip_silence_enabled"
        private const val KEY_HIDE_EXPLICIT = "hide_explicit_content"
        private const val KEY_EXPLICIT_ONLY = "explicit_only_content"
        private const val KEY_LYRICS_AI_BASE_URL = "lyrics_ai_base_url"
        private const val KEY_LYRICS_AI_MODEL = "lyrics_ai_model"
        private const val KEY_LYRICS_AI_API_KEY = "lyrics_ai_api_key"
        private const val KEY_LYRICS_TRANSLATION_LANGUAGE = "lyrics_translation_language"
        private const val KEY_LYRICS_DISPLAY_MODE = "lyrics_display_mode"
        private const val KEY_LOCAL_LIBRARY_GRANTED = "local_library_granted"
        private const val KEY_AUTO_DOWNLOAD_ON_LIKE = "auto_download_on_like"
        private const val KEY_AUTO_DOWNLOAD_SAVED_COLLECTIONS = "auto_download_saved_collections"
        private const val KEY_BLOCK_AI_ARTISTS = "block_ai_artists"
        private const val KEY_AI_BLOCKLIST_CACHE = "ai_blocklist_cache"
        private const val KEY_AI_BLOCKLIST_UPDATED_AT = "ai_blocklist_updated_at"
    }
}
