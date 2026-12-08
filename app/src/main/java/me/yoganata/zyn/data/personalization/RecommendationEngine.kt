package me.yoganata.zyn.data.personalization

import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.PlayStat
import me.yoganata.zyn.data.model.Song
import kotlin.math.exp

/** Seed song used to request radio/related songs from YouTube. */
data class RecommendationSeed(val song: Song, val weight: Double)

/** Candidate collected from several seeds before scoring. */
data class RecommendationCandidate(
    val song: Song,
    val seedHits: Int = 1,
    val seedWeight: Double = 0.0,
    val positionScore: Double = 0.0
)

/**
 * Zyn's local recommendation engine. All functions are pure (no Android/Room)
 * so they are easy to test and add no startup cost.
 *
 * The main signals follow patterns used by popular music clients: completion
 * (not just a click), recency, favorites, and a skip penalty. New candidates
 * still come from YouTube's radio/related graph, then are filtered and scored
 * on the device.
 */
object RecommendationEngine {

    private const val DAY_MS = 86_400_000L
    private const val RECENCY_HALF_LIFE_DAYS = 21.0
    private const val FORGOTTEN_AFTER_DAYS = 30L

    /**
     * Score 0..1 for one song. A [totalPlayedMs] of 0 (for example, a backfilled
     * old history entry) uses a 0.5 prior so it is not immediately treated as
     * a song that is always skipped.
     */
    fun songAffinity(stat: PlayStat, favorite: Boolean, now: Long): Double {
        if (stat.playCount <= 0) return 0.0
        val avgCompletion = if (stat.totalPlayedMs > 0L && stat.song.durationSec > 0L) {
            (stat.totalPlayedMs.toDouble() /
                (stat.playCount.toDouble() * stat.song.durationSec.toDouble() * 1000.0))
                .coerceIn(0.0, 1.0)
        } else {
            0.5
        }
        val skipRate = (stat.skipCount.toDouble() / stat.playCount.toDouble()).coerceIn(0.0, 1.0)
        val recency = recencyFactor(stat.lastPlayedAt, now)
        val favoriteBoost = if (favorite) 0.10 else 0.0
        return (0.45 * avgCompletion + 0.25 * recency + 0.20 * (1.0 - skipRate) + favoriteBoost)
            .coerceIn(0.0, 1.0)
    }

    /** Artist score 0..1: the average of its three best songs, normalized to the highest score. */
    fun artistAffinity(
        stats: List<PlayStat>,
        favorites: Set<String>,
        now: Long
    ): Map<String, Double> {
        val perArtist = LinkedHashMap<String, MutableList<Double>>()
        for (stat in stats) {
            val artist = stat.song.artist.trim()
            if (artist.isEmpty()) continue
            val score = songAffinity(stat, stat.song.videoId in favorites, now)
            perArtist.getOrPut(artist) { mutableListOf() }.add(score)
        }
        val averaged = perArtist.mapValues { (_, scores) ->
            scores.sortedDescending().take(3).average()
        }
        val max = averaged.values.maxOrNull() ?: 0.0
        if (max <= 0.0) return emptyMap()
        return averaged.mapValues { (_, value) -> (value / max).coerceIn(0.0, 1.0) }
    }

    /** How many seeds each history category may contribute. */
    data class SeedMix(
        val recent: Int,
        val top: Int,
        val favorites: Int
    )

    /**
     * Seed mix used by stable players: a small share of recent plays, all-time
     * top plays, and liked songs, so one category cannot crowd out the others.
     * The Low tier uses one slot per category; Mid and High grow to two.
     */
    fun seedMix(limit: Int): SeedMix = when {
        limit <= 1 -> SeedMix(recent = 1, top = 0, favorites = 0)
        limit == 2 -> SeedMix(recent = 1, top = 1, favorites = 0)
        limit == 3 -> SeedMix(recent = 1, top = 1, favorites = 1)
        limit == 4 -> SeedMix(recent = 2, top = 1, favorites = 1)
        limit == 5 -> SeedMix(recent = 2, top = 2, favorites = 1)
        else -> SeedMix(recent = 2, top = 2, favorites = 2)
    }

    /**
     * Selects up to [limit] seeds from the listening history. Recent plays,
     * all-time top plays, and favorites are mixed per [seedMix]; radio autoplay
     * never becomes a seed because only `explicitPlayCount > 0` is accepted.
     *
     * A fresh install has no history yet. Only then are the onboarding genres
     * and artists used as cold-start seeds, matching the starter rows used by
     * stable players. Once history exists it wins, as it does in those apps.
     */
    fun pickSeeds(
        recent: List<PlayStat>,
        top: List<PlayStat>,
        favorites: List<Song>,
        onboardingArtists: List<String>,
        fallbackSongs: List<Song>,
        now: Long,
        limit: Int = 6,
        genreSeeds: List<Song> = emptyList(),
        artistSeeds: List<Song> = emptyList()
    ): List<RecommendationSeed> {
        val favoriteIds = favorites.mapTo(HashSet()) { it.videoId }
        val rankedRecent = recent
            .filter { it.explicitPlayCount > 0 }
            .distinctBy { it.song.videoId }
            .sortedByDescending { songAffinity(it, it.song.videoId in favoriteIds, now) }
        val rankedTop = top
            .filter { it.explicitPlayCount > 0 }
            .distinctBy { it.song.videoId }
            .sortedByDescending { songAffinity(it, it.song.videoId in favoriteIds, now) }
        val hasHistory = rankedRecent.isNotEmpty() ||
            rankedTop.isNotEmpty() ||
            favorites.isNotEmpty()

        val selected = LinkedHashMap<String, RecommendationSeed>()
        val seedArtists = HashSet<String>()

        fun addSeed(song: Song, weight: Double, uniqueArtist: Boolean = true): Boolean {
            if (song.videoId in selected) return false
            val artistKey = song.artist.trim().lowercase()
            if (uniqueArtist && artistKey.isNotEmpty() && !seedArtists.add(artistKey)) {
                return false
            }
            selected[song.videoId] = RecommendationSeed(song, weight)
            return true
        }

        if (hasHistory) {
            val mix = seedMix(limit)
            fun addHistory(stats: List<PlayStat>, count: Int) {
                var taken = 0
                for (stat in stats) {
                    if (taken >= count || selected.size >= limit) break
                    val weight = songAffinity(stat, stat.song.videoId in favoriteIds, now)
                    if (weight <= 0.05) continue
                    if (addSeed(stat.song, weight)) taken += 1
                }
            }
            addHistory(rankedRecent, mix.recent)
            addHistory(rankedTop, mix.top)
            var favoriteSeeds = 0
            for (song in favorites) {
                if (favoriteSeeds >= mix.favorites || selected.size >= limit) break
                if (addSeed(song, 0.60)) favoriteSeeds += 1
            }

            // A short history can leave slots open after the unique-artist rule.
            // Fill them from the same three sources before giving up.
            if (selected.size < limit) {
                val filler = buildList {
                    addAll(rankedRecent.map { it.song })
                    addAll(rankedTop.map { it.song })
                    addAll(favorites)
                }
                for (song in filler) {
                    if (selected.size >= limit) break
                    if (addSeed(song, 0.55, uniqueArtist = false)) continue
                }
            }
            return selected.values.take(limit)
        }

        // Cold start: the user's explicit onboarding choices are the only
        // signals available. This is the same role as a starter row.
        for (song in genreSeeds) {
            if (selected.size >= limit) break
            addSeed(song, 0.70)
        }
        for (song in artistSeeds) {
            if (selected.size >= limit) break
            addSeed(song, 0.75)
        }
        val artistPicks = onboardingArtists
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val pool = buildList {
            addAll(artistSeeds)
            addAll(fallbackSongs)
        }
        for (artist in artistPicks) {
            if (selected.size >= limit) break
            val song = pool.firstOrNull { it.artist.equals(artist, ignoreCase = true) } ?: continue
            addSeed(song, 0.70)
        }
        return selected.values.take(limit)
    }

    /** Merges duplicate candidates from several seeds. */
    fun mergeCandidates(candidates: List<RecommendationCandidate>): List<RecommendationCandidate> {
        val merged = LinkedHashMap<String, RecommendationCandidate>()
        for (candidate in candidates) {
            val existing = merged[candidate.song.videoId]
            if (existing == null) {
                merged[candidate.song.videoId] = candidate
            } else {
                merged[candidate.song.videoId] = existing.copy(
                    seedHits = existing.seedHits + candidate.seedHits,
                    seedWeight = maxOf(existing.seedWeight, candidate.seedWeight),
                    positionScore = maxOf(existing.positionScore, candidate.positionScore)
                )
            }
        }
        return merged.values.toList()
    }

    /**
     * Scores and sorts candidates. [lastPlayedBySong] suppresses recently played
     * songs; [hiddenSongs]/[hiddenArtists] apply "Not interested"/"Don't
     * recommend artist" feedback.
     */
    fun rankCandidates(
        candidates: List<RecommendationCandidate>,
        artistScores: Map<String, Double>,
        hiddenSongs: Set<String>,
        hiddenArtists: Set<String>,
        lastPlayedBySong: Map<String, Long>,
        discovery: DiscoveryLevel,
        now: Long,
        limit: Int = 25,
        maxPerArtist: Int = 2
    ): List<Song> {
        if (candidates.isEmpty()) return emptyList()
        val hiddenArtistKeys = hiddenArtists.mapTo(HashSet()) { it.trim().lowercase() }
        val valid = candidates.filter { candidate ->
            val song = candidate.song
            if (song.videoId in hiddenSongs) return@filter false
            if (song.artist.trim().lowercase() in hiddenArtistKeys) return@filter false
            val duration = song.durationSec
            if (duration > 0L && (duration < 45L || duration > 900L)) return@filter false
            true
        }
        if (valid.isEmpty()) return emptyList()

        val maxHits = valid.maxOf { it.seedHits }.coerceAtLeast(1)
        val maxWeight = valid.maxOf { it.seedWeight }.coerceAtLeast(0.01)
        val scored = valid.map { candidate ->
            val song = candidate.song
            val artistScore = artistScores[song.artist] ?: 0.0
            val hitScore = candidate.seedHits.toDouble() / maxHits
            val weightScore = candidate.seedWeight / maxWeight
            val positionScore = candidate.positionScore.coerceIn(0.0, 1.0)
            var score = 0.40 * hitScore + 0.20 * weightScore +
                0.25 * artistScore + 0.10 * positionScore

            val lastPlayed = lastPlayedBySong[song.videoId]
            if (lastPlayed != null && lastPlayed > 0L) {
                val days = ((now - lastPlayed).coerceAtLeast(0L)).toDouble() / DAY_MS
                score -= when {
                    days < 1.0 -> 0.35
                    days < 3.0 -> 0.20
                    days < 7.0 -> 0.10
                    else -> 0.0
                }
            }

            val unfamiliar = artistScore < 0.05
            score += when (discovery) {
                DiscoveryLevel.FAMILIAR -> if (unfamiliar) -0.15 else 0.05
                DiscoveryLevel.BALANCED -> if (unfamiliar) 0.02 else 0.0
                DiscoveryLevel.DISCOVER -> if (unfamiliar) 0.15 else -0.05
            }
            song to score
        }.sortedByDescending { it.second }

        val result = ArrayList<Song>(limit)
        val chosenIds = HashSet<String>()
        val perArtist = HashMap<String, Int>()
        for ((song, _) in scored) {
            if (result.size >= limit) break
            if (song.videoId in chosenIds) continue
            val artistKey = song.artist.trim().lowercase()
            val count = perArtist[artistKey] ?: 0
            if (count >= maxPerArtist) continue
            result += song
            chosenIds += song.videoId
            perArtist[artistKey] = count + 1
        }
        if (result.size < limit) {
            for ((song, _) in scored) {
                if (result.size >= limit) break
                if (chosenIds.add(song.videoId)) result += song
            }
        }
        return result
    }

    /** The most frequently and strongly played songs. */
    fun topSongs(
        stats: List<PlayStat>,
        favorites: Set<String>,
        now: Long,
        limit: Int = 10
    ): List<Song> {
        return stats
            .filter { it.playCount > 0 }
            .sortedByDescending { songAffinity(it, it.song.videoId in favorites, now) }
            .take(limit)
            .map { it.song }
    }

    /** Songs that used to be played often but have not appeared for a while. */
    fun forgottenSongs(
        stats: List<PlayStat>,
        favorites: Set<String>,
        now: Long,
        limit: Int = 10
    ): List<Song> {
        val threshold = now - FORGOTTEN_AFTER_DAYS * DAY_MS
        return stats
            .filter { it.lastPlayedAt in 1 until threshold }
            .map { it to songAffinity(it, it.song.videoId in favorites, now) }
            .filter { it.second >= 0.35 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first.song }
    }

    /** Highest-scoring artist, used for the "Because you like X" row. */
    fun topArtist(
        stats: List<PlayStat>,
        favorites: Set<String>,
        now: Long
    ): String? = artistAffinity(stats, favorites, now).maxByOrNull { it.value }?.key

    private fun recencyFactor(lastPlayedAt: Long, now: Long): Double {
        if (lastPlayedAt <= 0L) return 0.0
        val days = ((now - lastPlayedAt).coerceAtLeast(0L)).toDouble() / DAY_MS
        return exp(-days / RECENCY_HALF_LIFE_DAYS)
    }
}
