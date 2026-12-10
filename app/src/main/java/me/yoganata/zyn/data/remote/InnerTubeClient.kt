package me.yoganata.zyn.data.remote

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.Lyrics
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.util.LrcParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * One page of the YouTube Music radio queue plus the next-page token.
 */
data class RadioPage(
    val songs: List<Song>,
    val continuation: String?
)

/** One Home response: quick-pick songs and mood/genre chips. */
data class HomeFeed(
    val songs: List<Song>,
    val chips: List<HomeChip>
)

/** One page of the YouTube Music artist search. */
data class ArtistPage(
    val artists: List<ArtistSuggestion>,
    val continuation: String?
)

/** One page of a song search. */
data class SongSearchPage(
    val songs: List<Song>,
    val continuation: String?
)

/** One page of a playlist search. */
data class PlaylistSearchPage(
    val playlists: List<PlaylistSummary>,
    val continuation: String?
)

/** One page of an album or artist search. */
data class CollectionSearchPage(
    val collections: List<CollectionSummary>,
    val continuation: String?
)

/** One page of songs inside a YouTube Music playlist. */
data class PlaylistSongsPage(
    val songs: List<Song>,
    val continuation: String?
)

/** The regional chart playlist and its songs. */
data class ChartFeed(
    val title: String,
    val songs: List<Song>
)

/**
 * A full artist browse page: header facts, the top-songs shelf, and the album,
 * single, and similar-artist carousels. Section titles are localized, so the
 * parser classifies cards by their own metadata instead.
 */
data class ArtistBrowsePage(
    val browseId: String,
    val name: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val description: String,
    val topSongs: List<Song>,
    val albums: List<CollectionSummary>,
    val singles: List<CollectionSummary>,
    val similarArtists: List<CollectionSummary>,
    val songsBrowseId: String?,
    val songsParams: String?
)

/** One "Performed by" or "Written by" row on the song credits dialog. */
data class SongCredit(
    val role: String,
    val names: List<String>
)

/**
 * Lightweight InnerTube (`youtubei/v1`) client with no login and no JavaScript engine.
 * It uses `OkHttp` and Android's built-in `org.json` to keep APK size and RAM use minimal.
 *
 * Audio streaming uses the VISIONOS client: it returns direct audio URLs in
 * `streamingData.adaptiveFormats` without `signatureCipher` or a PO token.
 */
class InnerTubeClient(
    /** InnerTube `hl`; follows the app language so UI and catalog match. */
    private val contentLanguage: () -> String
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /** Visitor ID for the VISIONOS client, reused until YouTube requests a new session. */
    @Volatile
    private var visitorData: String? = null

    /**
     * Fetches Quick Picks songs and mood chips from YouTube Music Home without login.
     */
    suspend fun fetchHome(): HomeFeed = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", "FEmusic_home")
        }
        val responseJson = postInnerTube(HOME_BROWSE_URL, body)
        HomeFeed(
            songs = InnerTubeParser.parseSongsFromJsonTree(responseJson).distinctBy { it.videoId },
            chips = InnerTubeParser.parseHomeChips(responseJson)
        )
    }

    /**
     * Fetches the Quick Picks song list from YouTube Music Home without login.
     */
    suspend fun fetchHomeQuickPicks(): List<Song> = fetchHome().songs

    /**
     * Loads a mood/genre feed using the Home chip's `browseEndpoint.params`.
     * Some mood pages (for example Gaming) are landing pages of playlists
     * instead of song lists, so the first playlist card is opened as a
     * fallback. If the chip has no params (a local curated chip), the result is
     * empty and the caller can use [searchSongs] instead.
     */
    suspend fun fetchHomeChipFeed(chip: HomeChip): List<Song> = withContext(Dispatchers.IO) {
        val params = chip.params?.takeIf { it.isNotBlank() } ?: return@withContext emptyList()
        val browseId = chip.browseId ?: "FEmusic_home"
        val body = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", browseId)
            put("params", params)
        }
        val responseJson = postInnerTube(HOME_BROWSE_URL, body)
        val songs = InnerTubeParser.parseSongsFromJsonTree(responseJson).distinctBy { it.videoId }
        if (songs.isNotEmpty()) return@withContext songs

        val playlist = InnerTubeParser.parseBrowsePlaylist(responseJson)
            ?: return@withContext emptyList()
        val pageBody = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", playlist.playlistId)
        }
        InnerTubeParser.parseSongsFromJsonTree(postInnerTube(HOME_BROWSE_URL, pageBody))
            .distinctBy { it.videoId }
    }

    /**
     * Fetches a radio queue (about 50 songs) seeded by [seedVideoId].
     * The Explore tab uses it to append songs when the user reaches the end of the list.
     */
    suspend fun fetchRadioSongs(seedVideoId: String): RadioPage = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("context", webRemixContext())
            put("videoId", seedVideoId)
            put("playlistId", "RDAMVM$seedVideoId")
        }
        val responseJson = postInnerTube("https://music.youtube.com/youtubei/v1/next?prettyPrint=false", body)
        RadioPage(
            songs = InnerTubeParser.parsePlaylistPanelSongs(responseJson),
            continuation = InnerTubeParser.parseRadioContinuationToken(responseJson)
        )
    }

    /** Continues the radio queue from the previous page's [continuation]. */
    suspend fun fetchRadioContinuation(continuation: String): RadioPage = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("context", webRemixContext())
            put("continuation", continuation)
        }
        val responseJson = postInnerTube("https://music.youtube.com/youtubei/v1/next?prettyPrint=false", body)
        RadioPage(
            songs = InnerTubeParser.parsePlaylistPanelSongs(responseJson),
            continuation = InnerTubeParser.parseRadioContinuationToken(responseJson)
        )
    }

    /**
     * Searches YouTube Music with the [query] keyword.
     */
    suspend fun searchSongs(query: String): List<Song> = searchSongPage(query).songs

    /** One page of song results, following YouTube's own continuation token. */
    suspend fun searchSongPage(
        query: String,
        continuation: String? = null
    ): SongSearchPage {
        val responseJson = searchResponse(query, continuation, SONG_FILTER_PARAMS)
        return SongSearchPage(
            songs = InnerTubeParser.parseSongsFromJsonTree(responseJson)
                .distinctBy { it.videoId },
            continuation = InnerTubeParser.parseContinuationToken(responseJson)
        )
    }

    /** One page of video results; videos play as audio like songs. */
    suspend fun searchVideoPage(
        query: String,
        continuation: String? = null
    ): SongSearchPage {
        val responseJson = searchResponse(query, continuation, VIDEO_FILTER_PARAMS)
        return SongSearchPage(
            songs = InnerTubeParser.parseSongsFromJsonTree(responseJson)
                .distinctBy { it.videoId },
            continuation = InnerTubeParser.parseContinuationToken(responseJson)
        )
    }

    /**
     * Searches community playlists. This is the filter that returns playlists
     * whose titles match the query; the featured filter only returns editorial
     * mixes such as "Rock Klasik Malaysia".
     */
    suspend fun searchPlaylistPage(
        query: String,
        continuation: String? = null
    ): PlaylistSearchPage {
        val responseJson = searchResponse(query, continuation, PLAYLIST_FILTER_PARAMS)
        return PlaylistSearchPage(
            playlists = InnerTubeParser.parsePlaylistSummariesFromJsonTree(responseJson)
                .distinctBy { it.browseId },
            continuation = InnerTubeParser.parseContinuationToken(responseJson)
        )
    }

    /** One page of YouTube's editorial/featured playlists. */
    suspend fun searchFeaturedPlaylistPage(
        query: String,
        continuation: String? = null
    ): PlaylistSearchPage {
        val responseJson = searchResponse(query, continuation, FEATURED_PLAYLIST_PARAMS)
        return PlaylistSearchPage(
            playlists = InnerTubeParser.parsePlaylistSummariesFromJsonTree(responseJson)
                .distinctBy { it.browseId },
            continuation = InnerTubeParser.parseContinuationToken(responseJson)
        )
    }

    /** One page of album results. */
    suspend fun searchAlbumPage(
        query: String,
        continuation: String? = null
    ): CollectionSearchPage {
        val responseJson = searchResponse(query, continuation, ALBUM_FILTER_PARAMS)
        return CollectionSearchPage(
            collections = InnerTubeParser.parseCollectionsFromJsonTree(
                responseJson,
                CollectionSummary.Kind.ALBUM
            ).distinctBy { it.browseId },
            continuation = InnerTubeParser.parseContinuationToken(responseJson)
        )
    }

    /** One page of artist results, with the artist's square profile image. */
    suspend fun searchArtistCollectionPage(
        query: String,
        continuation: String? = null
    ): CollectionSearchPage {
        val responseJson = searchResponse(query, continuation, ARTIST_FILTER_PARAMS)
        return CollectionSearchPage(
            collections = InnerTubeParser.parseCollectionsFromJsonTree(
                responseJson,
                CollectionSummary.Kind.ARTIST
            ).distinctBy { it.browseId },
            continuation = InnerTubeParser.parseContinuationToken(responseJson)
        )
    }

    private suspend fun searchResponse(
        query: String,
        continuation: String?,
        params: String
    ): JSONObject = withContext(Dispatchers.IO) {
        if (query.isBlank() && continuation == null) return@withContext JSONObject()
        val body = JSONObject().apply {
            put("context", webRemixContext())
            if (continuation != null) {
                put("continuation", continuation)
            } else {
                put("query", query)
                put("params", params)
            }
        }
        postInnerTube(SEARCH_URL, body)
    }

    /** Loads one page of songs from a YouTube Music playlist browse id. */
    suspend fun fetchPlaylistSongsPage(
        browseId: String,
        continuation: String? = null
    ): PlaylistSongsPage = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("context", webRemixContext())
            if (continuation != null) {
                put("continuation", continuation)
            } else {
                put("browseId", browseId)
            }
        }
        val responseJson = postInnerTube(HOME_BROWSE_URL, body)
        PlaylistSongsPage(
            songs = InnerTubeParser.parseSongsFromJsonTree(responseJson)
                .distinctBy { it.videoId },
            continuation = InnerTubeParser.parsePlaylistContinuationToken(responseJson)
        )
    }

    /**
     * Loads a full artist page. The page's top-songs shelf only shows five
     * rows; when YouTube offers a "show all" browse target, its full list is
     * fetched so Play and Shuffle start the complete top songs.
     */
    suspend fun fetchArtistBrowsePage(browseId: String): ArtistBrowsePage? =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", browseId)
            }
            val page = InnerTubeParser.parseArtistBrowsePage(
                postInnerTube(HOME_BROWSE_URL, body),
                browseId
            ) ?: return@withContext null
            val songsBrowseId = page.songsBrowseId ?: return@withContext page
            val allSongs = try {
                fetchArtistSongsPage(songsBrowseId, page.songsParams)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                // The header and shelves are still useful when the full top
                // songs page fails; keep the five songs from the shelf.
                Log.w("Zyn", "Artist top songs page failed", e)
                emptyList()
            } catch (e: JSONException) {
                Log.w("Zyn", "Artist top songs page did not parse", e)
                emptyList()
            }
            if (allSongs.isEmpty()) {
                page
            } else {
                page.copy(topSongs = allSongs)
            }
        }

    /** Loads every top song of an artist from the shelf's "show all" target. */
    suspend fun fetchArtistSongsPage(browseId: String, params: String?): List<Song> =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", browseId)
                if (params != null) put("params", params)
            }
            InnerTubeParser.parseSongsFromJsonTree(postInnerTube(HOME_BROWSE_URL, body))
                .distinctBy { it.videoId }
        }

    /**
     * Loads the credits dialog for [song]. YouTube returns it as a popup
     * action, not a normal browse page. The row menu carries the real
     * `MPTC…` id; for rows loaded from storage the id is resolved by searching
     * the song and matching its video id.
     */
    suspend fun fetchSongCredits(song: Song): List<SongCredit> {
        val stored = song.creditsBrowseId
        if (stored != null) return browseCredits(stored)
        val direct = browseCredits("MPTC${song.videoId}")
        if (direct.isNotEmpty()) return direct
        val resolved = resolveCreditsBrowseId(song) ?: return emptyList()
        if (resolved == "MPTC${song.videoId}") return emptyList()
        return browseCredits(resolved)
    }

    private suspend fun browseCredits(browseId: String): List<SongCredit> =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", browseId)
            }
            InnerTubeParser.parseTrackCredits(postInnerTube(HOME_BROWSE_URL, body))
        }

    private suspend fun resolveCreditsBrowseId(song: Song): String? {
        val query = "${song.title} ${song.artist}".trim()
        if (query.isEmpty()) return null
        return searchSongs(query)
            .firstOrNull { it.videoId == song.videoId }
            ?.creditsBrowseId
    }

    /**
     * Searches YouTube Music for artists matching [query], returning names and
     * square profile images for the setup and Settings pickers.
     */
    suspend fun searchArtists(
        query: String,
        continuation: String? = null
    ): ArtistPage {
        val responseJson = searchResponse(query, continuation, ARTIST_FILTER_PARAMS)
        return ArtistPage(
            artists = InnerTubeParser.parseArtistsFromJsonTree(responseJson)
                .distinctBy { it.name.lowercase() },
            continuation = InnerTubeParser.parseContinuationToken(responseJson)
        )
    }

    /**
     * Loads YouTube Music's mood/genre buttons for Explore. Each chip carries
     * the browse id and params used by [fetchHomeChipFeed].
     */
    suspend fun fetchExploreGenres(): List<HomeChip> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", EXPLORE_BROWSE_ID)
        }
        InnerTubeParser.parseMoodGenres(postInnerTube(HOME_BROWSE_URL, body))
    }

    /**
     * Autocomplete terms for the Explore field. YouTube returns text
     * suggestions plus song/artist rows; the field only needs the text.
     */
    suspend fun fetchSearchSuggestions(input: String): List<String> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("context", webRemixContext())
            put("input", input)
        }
        InnerTubeParser.parseSearchSuggestions(postInnerTube(SUGGESTIONS_URL, body))
    }

    /** Loads the new-releases page: albums/singles and new music videos. */
    suspend fun fetchNewReleases(): NewReleases = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", NEW_RELEASES_BROWSE_ID)
        }
        InnerTubeParser.parseNewReleases(postInnerTube(HOME_BROWSE_URL, body))
    }

    /**
     * Loads the charts page for [countryCode] (two letters, `ZZ` for Global).
     * The country is a form selection, not a browse param.
     */
    suspend fun fetchCharts(countryCode: String? = null): ChartsPage? =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", CHARTS_BROWSE_ID)
                if (countryCode != null) {
                    put(
                        "formData",
                        JSONObject().put("selectedValues", JSONArray().put(countryCode))
                    )
                }
            }
            InnerTubeParser.parseChartsPage(postInnerTube(HOME_BROWSE_URL, body))
        }

    /**
     * Loads the regional chart playlist (for example "Trending 20 Indonesia")
     * and its songs. Charts are YouTube's own data, not a local search.
     */
    suspend fun fetchChartFeed(): ChartFeed? = withContext(Dispatchers.IO) {
        val chartsBody = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", CHARTS_BROWSE_ID)
        }
        val charts = postInnerTube(HOME_BROWSE_URL, chartsBody)
        val playlist = InnerTubeParser.parseBrowsePlaylist(charts) ?: return@withContext null
        val pageBody = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", playlist.playlistId)
        }
        val songs = InnerTubeParser.parseSongsFromJsonTree(
            postInnerTube(HOME_BROWSE_URL, pageBody)
        ).distinctBy { it.videoId }
        if (songs.isEmpty()) {
            null
        } else {
            ChartFeed(title = playlist.title, songs = songs)
        }
    }

    /**
     * Fetches an audio stream URL close to [targetBitrateBps].
     *
     * The VISIONOS client returns a direct `url` in `streamingData.adaptiveFormats`,
     * so there is no need to decipher `signatureCipher` or create a PO token.
     */
    suspend fun resolveAudioStreamUrl(videoId: String, targetBitrateBps: Int = 128_000): String =
        withContext(Dispatchers.IO) {
            var visitor = ensureVisionOsVisitorData()
            var responseJson = postVisionOsPlayer(videoId, visitor)
            var streamUrl = InnerTubeParser.selectPreferredAudioUrl(responseJson, targetBitrateBps)

            if (streamUrl == null) {
                // The visitor may expire; mint a new session and retry once.
                visitorData = null
                visitor = ensureVisionOsVisitorData()
                responseJson = postVisionOsPlayer(videoId, visitor)
                streamUrl = InnerTubeParser.selectPreferredAudioUrl(responseJson, targetBitrateBps)
            }

            streamUrl ?: error("No audio stream found for: $videoId")
        }

    /**
     * Fetches plain and synchronized lyrics on demand from LRCLIB.
     *
     * `plainLyrics` is the fallback when the song has no timing, while
     * `syncedLyrics` is parsed into karaoke lines.
     */
    suspend fun fetchLyrics(title: String, artist: String): Lyrics? = withContext(Dispatchers.IO) {
        val cleanTitle = URLEncoder.encode(title, "UTF-8")
        val cleanArtist = URLEncoder.encode(artist, "UTF-8")
        val url = "https://lrclib.net/api/get?track_name=$cleanTitle&artist_name=$cleanArtist"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "ZynAndroid/1.0")
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val raw = resp.body.string()
            val payload = JSONObject(raw)
            val plain = payload.optString("plainLyrics").takeIf { it.isNotBlank() }
            val syncedLines = payload.optString("syncedLyrics")
                .takeIf { it.isNotBlank() }
                ?.let(LrcParser::parse)
                .orEmpty()
            val plainText = plain
                ?: syncedLines.joinToString("\n") { it.text }.takeIf { it.isNotBlank() }
            if (plainText == null) {
                null
            } else {
                Lyrics(plain = plainText, lines = syncedLines)
            }
        }
    }

    private fun postVisionOsPlayer(videoId: String, visitor: String?): JSONObject {
        val body = JSONObject().apply {
            put("context", visionOsContext(visitor))
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        return postInnerTube(VISIONOS_PLAYER_URL, body, visionOsHeaders(visitor))
    }

    private fun ensureVisionOsVisitorData(): String? {
        visitorData?.let { return it }
        val body = JSONObject().apply {
            put("context", visionOsContext(null))
        }
        val responseJson = postInnerTube(VISIONOS_VISITOR_URL, body, visionOsHeaders(null))
        val minted = responseJson.optJSONObject("responseContext")
            ?.optString("visitorData")
            ?.takeIf { it.isNotBlank() }
        if (minted != null) visitorData = minted
        return minted
    }

    private fun postInnerTube(
        url: String,
        payload: JSONObject,
        headers: Map<String, String> = emptyMap()
    ): JSONObject {
        val builder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("User-Agent", DEFAULT_USER_AGENT)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
        headers.forEach { (name, value) -> builder.header(name, value) }

        val request = builder.build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) error("InnerTube HTTP ${resp.code}")
            return JSONObject(resp.body.string())
        }
    }

    private fun webRemixContext(): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20241127.01.00")
            put("hl", contentLanguage())
            put("gl", ContentLocale.country())
        })
    }

    private fun visionOsContext(visitor: String?): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", "VISIONOS")
            put("clientVersion", "1.04")
            put("osName", "visionOS")
            put("osVersion", "26.6.0.23O770")
            put("deviceMake", "Apple")
            put("deviceModel", "RealityDevice17,1")
            put("platform", "MOBILE")
            put("clientScreen", "WATCH")
            put("hl", contentLanguage())
            put("gl", ContentLocale.country())
            if (!visitor.isNullOrBlank()) put("visitorData", visitor)
        })
    }

    private fun visionOsHeaders(visitor: String?): Map<String, String> = buildMap {
        put("User-Agent", VISIONOS_USER_AGENT)
        put("Origin", "https://www.youtube.com")
        put("Referer", "https://www.youtube.com/")
        put("X-YouTube-Client-Name", "101")
        put("X-YouTube-Client-Version", "1.04")
        put("X-Goog-Api-Format-Version", "2")
        if (!visitor.isNullOrBlank()) put("X-Goog-Visitor-Id", visitor)
    }

    companion object {
        private const val HOME_BROWSE_URL =
            "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
        private const val SEARCH_URL =
            "https://music.youtube.com/youtubei/v1/search?prettyPrint=false"
        private const val CHARTS_BROWSE_ID = "FEmusic_charts"
        private const val NEW_RELEASES_BROWSE_ID = "FEmusic_new_releases"
        private const val SUGGESTIONS_URL =
            "https://music.youtube.com/youtubei/v1/music/get_search_suggestions?prettyPrint=false"
        private const val EXPLORE_BROWSE_ID = "FEmusic_moods_and_genres"
        private const val SONG_FILTER_PARAMS = "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D"
        private const val VIDEO_FILTER_PARAMS = "EgWKAQIQAWoKEAMQBBAJEAoQBQ%3D%3D"
        private const val ALBUM_FILTER_PARAMS = "EgWKAQIYAWoKEAMQBBAJEAoQBQ%3D%3D"
        private const val ARTIST_FILTER_PARAMS = "EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D"
        private const val PLAYLIST_FILTER_PARAMS = "EgeKAQQoAEABagoQAxAEEAoQCRAF"
        private const val FEATURED_PLAYLIST_PARAMS = "EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D"
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"
        private const val VISIONOS_USER_AGENT =
            "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; US)"
        private const val VISIONOS_PLAYER_URL =
            "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        private const val VISIONOS_VISITOR_URL =
            "https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false"
    }
}
