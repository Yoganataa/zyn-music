package me.yoganata.zyn.data.personalization

import android.util.Log
import kotlinx.coroutines.CancellationException
import me.yoganata.zyn.MusicApplication
import me.yoganata.zyn.data.local.AppPreferences
import me.yoganata.zyn.data.local.CachedPersonalHome
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.local.HiddenRecommendationType
import me.yoganata.zyn.data.local.toPlayStat
import me.yoganata.zyn.data.local.toSong
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.GenreCatalog
import me.yoganata.zyn.data.model.PersonalRow
import me.yoganata.zyn.data.model.PersonalRowIds
import me.yoganata.zyn.data.model.PlayStat
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.remote.InnerTubeClient
import me.yoganata.zyn.util.hasNetwork
import org.json.JSONException
import java.io.IOException

/**
 * Builds Home recommendation rows from local play history and the YouTube
 * radio graph. The flow follows the one used by stable music clients: recent
 * plays, all-time top plays, and liked songs share the seed budget; the
 * onboarding genres and artists are only cold-start signals.
 *
 * The class has no UI state. `MainViewModel` owns the flows and jobs; this
 * class owns network work, row assembly, and the small in-memory caches.
 */
class PersonalHomeCoordinator(
    private val app: MusicApplication,
    private val prefs: AppPreferences,
    private val innerTube: InnerTubeClient,
    private val deviceProfile: DeviceProfile
) {

    /** Rows plus the play count they were built from. */
    data class Snapshot(
        val rows: List<PersonalRow>,
        val signalPlays: Int,
        val fromCache: Boolean
    )

    private data class CachedGenreSongs(val songs: List<Song>, val savedAt: Long)

    private val genreCache = object : LinkedHashMap<String, CachedGenreSongs>(8, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CachedGenreSongs>?
        ): Boolean = size > GENRE_CACHE_MAX
    }

    private val artistCache = object : LinkedHashMap<String, CachedGenreSongs>(8, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CachedGenreSongs>?
        ): Boolean = size > ARTIST_CACHE_MAX
    }

    fun cachedRows(): CachedPersonalHome? = app.personalHomeCache.load()

    /**
     * Returns rows from a fresh cache when possible. [fallbackSongs] supplies
     * songs by onboarding artists when the network cannot be reached.
     */
    suspend fun load(
        force: Boolean,
        startedAt: Long,
        fallbackSongs: List<Song>
    ): Snapshot {
        if (!prefs.personalizationEnabled) {
            app.personalHomeCache.clear()
            return Snapshot(emptyList(), 0, fromCache = false)
        }

        val lite = prefs.liteMode
        val totalPlays = app.database.songStatsDao().totalPlays()
        val hidden = app.database.hiddenRecommendationDao().all()
        val hiddenSongs = hidden
            .filter { it.type == HiddenRecommendationType.SONG }
            .mapTo(HashSet()) { it.itemKey }
        val hiddenArtistKeys = hidden
            .filter { it.type == HiddenRecommendationType.ARTIST }
            .mapTo(HashSet()) { it.itemKey.lowercase() }

        val cached = app.personalHomeCache.load()
        val cachedRows = cached?.let {
            filterHiddenRows(it.rows, hiddenSongs, hiddenArtistKeys)
        }.orEmpty()

        if (!force && cached != null && cached.isFresh(
                maxAgeMs = if (lite) PERSONAL_CACHE_TTL_LITE_MS else PERSONAL_CACHE_TTL_MS,
                currentPlays = totalPlays
            )
        ) {
            return Snapshot(cachedRows, cached.signalPlays, fromCache = true)
        }
        if (!app.hasNetwork()) {
            return Snapshot(cachedRows, cached?.signalPlays ?: 0, fromCache = true)
        }

        val recentStats = app.database.songStatsDao().recent(STATS_FETCH_LIMIT)
        val topStats = app.database.songStatsDao().top(STATS_FETCH_LIMIT)
        val recent = recentStats.map { it.toPlayStat() }
        val top = topStats.map { it.toPlayStat() }
        val favorites = app.database.favoriteDao().getAll().map { it.toSong() }
        val totalPlaysNow = app.database.songStatsDao().totalPlays()

        val seedLimit = if (lite) {
            minOf(LITE_SEED_LIMIT, deviceProfile.personalSeedLimit)
        } else {
            deviceProfile.personalSeedLimit
        }
        val hasHistory = recent.any { it.explicitPlayCount > 0 } ||
            top.any { it.explicitPlayCount > 0 } ||
            favorites.isNotEmpty()

        val genreSeeds: List<Song>
        val artistSeeds: List<Song>
        if (hasHistory) {
            genreSeeds = emptyList()
            artistSeeds = emptyList()
        } else {
            // Keep at least one slot for an artist pick so both onboarding
            // choices can start a fresh install, as in the stable-player
            // starter flow.
            val artistReserve = if (prefs.favoriteArtists.isEmpty()) 0 else 1
            val genreLimit = (seedLimit - artistReserve).coerceAtLeast(1)
            genreSeeds = resolveGenreSeeds(prefs.favoriteGenres, genreLimit, startedAt)
            artistSeeds = resolveArtistSeeds(
                artists = prefs.favoriteArtists,
                limit = (seedLimit - genreSeeds.size).coerceAtLeast(0),
                startedAt = startedAt
            )
        }

        val seeds = RecommendationEngine.pickSeeds(
            recent = recent,
            top = top,
            favorites = favorites,
            onboardingArtists = prefs.favoriteArtists,
            fallbackSongs = fallbackSongs,
            now = startedAt,
            limit = seedLimit,
            genreSeeds = genreSeeds,
            artistSeeds = artistSeeds
        )
        if (seeds.isEmpty()) {
            app.personalHomeCache.clear()
            return Snapshot(emptyList(), totalPlaysNow, fromCache = false)
        }

        val candidates = collectCandidates(seeds)
        val merged = RecommendationEngine.mergeCandidates(candidates)
        val allStats = (recent + top).distinctBy { it.song.videoId }
        val favoriteIds = favorites.mapTo(HashSet()) { it.videoId }
        val artistScores = RecommendationEngine.artistAffinity(allStats, favoriteIds, startedAt)
        val lastPlayed = allStats.associate { it.song.videoId to it.lastPlayedAt }
        val rows = buildRows(
            recent = recent,
            top = top,
            favorites = favorites,
            favoriteIds = favoriteIds,
            hiddenSongs = hiddenSongs,
            hiddenArtistKeys = hiddenArtistKeys,
            merged = merged,
            artistScores = artistScores,
            lastPlayed = lastPlayed,
            discovery = prefs.discoveryLevel,
            now = startedAt,
            lite = lite
        )

        app.personalHomeCache.save(
            CachedPersonalHome(
                rows = rows,
                savedAt = System.currentTimeMillis(),
                signalPlays = totalPlaysNow
            )
        )
        return Snapshot(rows, totalPlaysNow, fromCache = false)
    }

    /** Drops cached genre and artist searches after the user changes taste. */
    fun clearTasteCaches() {
        genreCache.clear()
        artistCache.clear()
    }

    /**
     * Fetches one radio page per seed. One failed seed only loses its own
     * candidates, so a single network error cannot empty the whole feed.
     */
    private suspend fun collectCandidates(
        seeds: List<RecommendationSeed>
    ): List<RecommendationCandidate> {
        val candidates = mutableListOf<RecommendationCandidate>()
        for (seed in seeds) {
            if (!app.hasNetwork()) break
            try {
                val page = innerTube.fetchRadioSongs(seed.song.videoId)
                page.songs.take(SEED_CANDIDATE_LIMIT).forEachIndexed { index, song ->
                    if (song.videoId != seed.song.videoId) {
                        candidates += RecommendationCandidate(
                            song = song,
                            seedHits = 1,
                            seedWeight = seed.weight,
                            positionScore = 1.0 - index.toDouble() / SEED_CANDIDATE_LIMIT
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.d("Zyn", "Radio seed failed: ${seed.song.videoId}", e)
            } catch (e: JSONException) {
                Log.d("Zyn", "Radio seed response invalid: ${seed.song.videoId}", e)
            }
        }
        return candidates
    }

    private suspend fun buildRows(
        recent: List<PlayStat>,
        top: List<PlayStat>,
        favorites: List<Song>,
        favoriteIds: Set<String>,
        hiddenSongs: Set<String>,
        hiddenArtistKeys: Set<String>,
        merged: List<RecommendationCandidate>,
        artistScores: Map<String, Double>,
        lastPlayed: Map<String, Long>,
        discovery: DiscoveryLevel,
        now: Long,
        lite: Boolean
    ): List<PersonalRow> {
        val rows = mutableListOf<PersonalRow>()
        val used = HashSet<String>()

        fun isHidden(song: Song): Boolean =
            song.videoId in hiddenSongs ||
                song.artist.trim().lowercase() in hiddenArtistKeys

        fun addRow(id: String, songs: List<Song>, artist: String? = null, genre: String? = null) {
            if (songs.size >= MIN_ROW_SONGS) {
                rows += PersonalRow(id = id, artist = artist, genre = genre, songs = songs)
            }
        }

        // 1. Local Quick Picks: the most-played songs of the last 30 days.
        // This is a database read, so it works with no network.
        val quick = app.database.songStatsDao()
            .topSince(now - QUICK_PICKS_WINDOW_MS, if (lite) 10 else QUICK_PICKS_LIMIT)
            .map { it.toSong() }
            .filterNot(::isHidden)
            .distinctBy { it.videoId }
            .take(if (lite) 10 else QUICK_PICKS_LIMIT)
        if (quick.size >= MIN_ROW_SONGS) {
            rows += PersonalRow(PersonalRowIds.QUICK_PICKS, songs = quick)
            used.addAll(quick.map { it.videoId })
        }

        // 2. Daily Discover: related songs from the history-based seeds.
        val forYou = RecommendationEngine.rankCandidates(
            candidates = merged,
            artistScores = artistScores,
            hiddenSongs = hiddenSongs,
            hiddenArtists = hiddenArtistKeys,
            lastPlayedBySong = lastPlayed,
            discovery = discovery,
            now = now,
            limit = if (lite) 12 else 20
        ).filter { used.add(it.videoId) }
        if (forYou.size >= MIN_ROW_SONGS) {
            rows += PersonalRow(PersonalRowIds.FOR_YOU, songs = forYou)
        }

        // 3. Explicit genre rows. The searches are cached and independent of
        // the seed budget, so a genre pick stays visible even when history is
        // the dominant signal.
        val genres = GenreCatalog.sanitize(prefs.favoriteGenres)
            .let { rotate(it, refreshOffset(now)) }
            .take(if (lite) 2 else 3)
        for (genreId in genres) {
            val songs = genreSongs(genreId)
                .asSequence()
                .filterNot(::isHidden)
                .distinctBy { it.videoId }
                .take(if (lite) 6 else 8)
                .toList()
            addRow(PersonalRowIds.GENRE, songs, genre = genreId)
        }

        // 4. Explicit artist rows, plus the strongest artist from history.
        // The map keeps display casing while deduplicating case-insensitively.
        val artistRows = LinkedHashMap<String, String>()
        fun addArtistRow(name: String) {
            val trimmed = name.trim()
            if (trimmed.isNotEmpty()) artistRows.putIfAbsent(trimmed.lowercase(), trimmed)
        }
        prefs.favoriteArtists
            .let { rotate(it, refreshOffset(now)) }
            .take(if (lite) 1 else 2)
            .forEach(::addArtistRow)
        RecommendationEngine.topArtist(recent + top, favoriteIds, now)?.let(::addArtistRow)
        var artistCount = 0
        for (artist in artistRows.values) {
            if (artistCount >= (if (lite) 2 else 3)) break
            if (artist.trim().lowercase() in hiddenArtistKeys) continue
            val songs = artistSongs(artist)
                .asSequence()
                .filterNot(::isHidden)
                .distinctBy { it.videoId }
                .take(if (lite) 5 else 8)
                .toList()
            if (songs.size >= MIN_ROW_SONGS) {
                rows += PersonalRow(PersonalRowIds.ARTIST, artist = artist, songs = songs)
                artistCount += 1
            }
        }

        // 5. All-time rows keep the "recently played" and "forgotten" views
        // available even when Quick Picks covers the last 30 days.
        val topSongs = RecommendationEngine.topSongs(
            stats = top,
            favorites = favoriteIds,
            now = now,
            limit = if (lite) 6 else 10
        ).filterNot(::isHidden).filter { used.add(it.videoId) }
        if (topSongs.size >= MIN_ROW_SONGS) {
            rows += PersonalRow(PersonalRowIds.TOP, songs = topSongs)
        }

        val forgotten = RecommendationEngine.forgottenSongs(
            stats = top,
            favorites = favoriteIds,
            now = now,
            limit = if (lite) 6 else 10
        ).filterNot(::isHidden).filter { used.add(it.videoId) }
        if (forgotten.size >= MIN_ROW_SONGS) {
            rows += PersonalRow(PersonalRowIds.FORGOTTEN, songs = forgotten)
        }
        return rows
    }

    private suspend fun resolveGenreSeeds(
        genreIds: List<String>,
        limit: Int,
        startedAt: Long
    ): List<Song> {
        val ids = rotate(GenreCatalog.sanitize(genreIds), refreshOffset(startedAt))
            .take(limit.coerceAtLeast(0))
        if (ids.isEmpty()) return emptyList()
        val songs = mutableListOf<Song>()
        val artists = HashSet<String>()
        val knownIds = HashSet<String>()
        for (id in ids) {
            val song = genreSongs(id).firstOrNull {
                it.videoId !in knownIds && it.artist.trim().lowercase() !in artists
            } ?: continue
            songs += song
            knownIds += song.videoId
            artists += song.artist.trim().lowercase()
        }
        return songs
    }

    private suspend fun resolveArtistSeeds(
        artists: List<String>,
        limit: Int,
        startedAt: Long
    ): List<Song> {
        val names = rotate(artists.map { it.trim() }.filter { it.isNotEmpty() }, refreshOffset(startedAt))
            .take(limit.coerceAtLeast(0))
        val songs = mutableListOf<Song>()
        for (name in names) {
            val song = artistSongs(name).firstOrNull() ?: continue
            if (songs.none { it.videoId == song.videoId }) songs += song
        }
        return songs
    }

    private suspend fun genreSongs(genreId: String): List<Song> {
        val key = "$genreId|${prefs.appLanguage.code}"
        val now = System.currentTimeMillis()
        genreCache[key]?.takeIf { now - it.savedAt <= GENRE_CACHE_TTL_MS }?.let {
            return it.songs
        }
        val query = GenreCatalog.byId(genreId)?.query(prefs.appLanguage.code) ?: return emptyList()
        val found = try {
            innerTube.searchSongs(query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.d("Zyn", "Genre search failed: $genreId", e)
            emptyList()
        } catch (e: JSONException) {
            Log.d("Zyn", "Genre search response invalid: $genreId", e)
            emptyList()
        }
        if (found.isNotEmpty()) {
            genreCache[key] = CachedGenreSongs(found.take(GENRE_ROW_CANDIDATES), now)
        }
        return found.take(GENRE_ROW_CANDIDATES)
    }

    private suspend fun artistSongs(artist: String): List<Song> {
        val key = "$artist|${prefs.appLanguage.code}"
        val now = System.currentTimeMillis()
        artistCache[key]?.takeIf { now - it.savedAt <= ARTIST_CACHE_TTL_MS }?.let {
            return it.songs
        }
        val found = try {
            innerTube.searchSongs(artist)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.d("Zyn", "Artist search failed: $artist", e)
            emptyList()
        } catch (e: JSONException) {
            Log.d("Zyn", "Artist search response invalid: $artist", e)
            emptyList()
        }
        val byArtist = found.filter { it.artist.contains(artist, ignoreCase = true) }
        val songs = (byArtist.ifEmpty { found })
            .distinctBy { it.videoId }
            .take(ARTIST_ROW_CANDIDATES)
        if (songs.isNotEmpty()) {
            artistCache[key] = CachedGenreSongs(songs, now)
        }
        return songs
    }

    /** Removes hidden songs/artists from already stored rows. */
    fun filterHiddenRows(
        rows: List<PersonalRow>,
        hiddenSongs: Set<String>,
        hiddenArtistKeys: Set<String>
    ): List<PersonalRow> = rows.mapNotNull { row ->
        if (row.artist?.trim()?.lowercase()?.let { it in hiddenArtistKeys } == true) {
            return@mapNotNull null
        }
        val songs = row.songs.filterNot { song ->
            song.videoId in hiddenSongs ||
                song.artist.trim().lowercase() in hiddenArtistKeys
        }
        if (songs.isEmpty()) null else row.copy(songs = songs)
    }

    private fun refreshOffset(now: Long): Int =
        ((now / PERSONAL_CACHE_TTL_MS) % Int.MAX_VALUE).toInt()

    private fun <T> rotate(items: List<T>, offset: Int): List<T> {
        if (items.size <= 1) return items
        val start = ((offset % items.size) + items.size) % items.size
        return items.drop(start) + items.take(start)
    }

    private companion object {
        const val PERSONAL_CACHE_TTL_MS = 6L * 60L * 60L * 1000L
        const val PERSONAL_CACHE_TTL_LITE_MS = 12L * 60L * 60L * 1000L
        const val QUICK_PICKS_WINDOW_MS = 30L * 24L * 60L * 60L * 1000L
        const val QUICK_PICKS_LIMIT = 20
        const val STATS_FETCH_LIMIT = 200
        const val SEED_CANDIDATE_LIMIT = 30
        const val GENRE_ROW_CANDIDATES = 12
        const val ARTIST_ROW_CANDIDATES = 12
        const val GENRE_CACHE_MAX = 8
        const val ARTIST_CACHE_MAX = 8
        const val GENRE_CACHE_TTL_MS = 6L * 60L * 60L * 1000L
        const val ARTIST_CACHE_TTL_MS = 12L * 60L * 60L * 1000L
        const val LITE_SEED_LIMIT = 3
        const val MIN_ROW_SONGS = 3
    }
}
