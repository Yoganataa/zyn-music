package me.yoganata.zyn.data.personalization

import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.PlayStat
import me.yoganata.zyn.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for pure local recommendation logic (no Android/Room). */
class RecommendationEngineTest {

    private val now = 1_700_000_000_000L
    private val day = 86_400_000L

    private fun song(
        id: String,
        artist: String = "Artist",
        durationSec: Long = 200L
    ) = Song(
        videoId = id,
        title = "Song $id",
        artist = artist,
        thumbnailUrl = "",
        durationSec = durationSec
    )

    private fun stat(
        id: String,
        artist: String = "Artist",
        playCount: Int = 5,
        completed: Int = 3,
        skipped: Int = 0,
        playedMs: Long = playCount * 200_000L,
        lastPlayedAt: Long = now - day,
        durationSec: Long = 200L,
        explicitPlayCount: Int = playCount,
        radioPlayCount: Int = 0
    ) = PlayStat(
        song = song(id, artist, durationSec),
        playCount = playCount,
        totalPlayedMs = playedMs,
        completedCount = completed,
        skipCount = skipped,
        firstPlayedAt = lastPlayedAt - day,
        lastPlayedAt = lastPlayedAt,
        explicitPlayCount = explicitPlayCount,
        radioPlayCount = radioPlayCount
    )

    @Test
    fun songAffinity_rewardsCompletionAndPunishesSkips() {
        val completed = stat("a", playCount = 10, skipped = 0)
        val skipped = stat(
            "b",
            playCount = 10,
            skipped = 10,
            playedMs = 10L * 20_000L,
            lastPlayedAt = now - 60 * day
        )

        assertTrue(RecommendationEngine.songAffinity(completed, favorite = false, now) > 0.8)
        assertTrue(RecommendationEngine.songAffinity(skipped, favorite = false, now) < 0.2)
    }

    @Test
    fun songAffinity_favoriteAddsASmallBoost() {
        val plain = stat("a")
        val favorite = RecommendationEngine.songAffinity(plain, favorite = true, now)
        val normal = RecommendationEngine.songAffinity(plain, favorite = false, now)

        assertEquals(0.10, favorite - normal, 0.0001)
    }

    @Test
    fun artistAffinity_normalizesTheStrongestArtistToOne() {
        val stats = listOf(
            stat("a1", artist = "Strong", playCount = 8),
            stat("a2", artist = "Strong", playCount = 7),
            stat("b1", artist = "Lemah", playCount = 1, skipped = 4, playedMs = 20_000L)
        )

        val scores = RecommendationEngine.artistAffinity(stats, favorites = emptySet(), now)

        assertEquals(1.0, scores.getValue("Strong"), 0.0001)
        assertTrue(scores.getValue("Lemah") < 0.5)
        assertFalse(scores.containsKey(""))
    }

    @Test
    fun pickSeeds_combinesStatsOnboardingAndFavoritesWithoutDuplicates() {
        val stats = listOf(
            stat("a", artist = "Artis A"),
            stat("b", artist = "Artis B"),
            stat("c", artist = "Artis C")
        )
        val favorites = listOf(song("d", artist = "Artis D"))
        val seeds = RecommendationEngine.pickSeeds(
            stats = stats,
            favorites = favorites,
            onboardingArtists = listOf("Artis C"),
            fallbackSongs = emptyList(),
            now = now,
            limit = 3
        )

        assertEquals(3, seeds.size)
        assertEquals(3, seeds.map { it.song.videoId }.distinct().size)
        assertTrue(seeds.any { it.song.videoId == "c" })
    }

    @Test
    fun pickSeeds_ignoresRadioOnlyPlays() {
        val stats = listOf(
            stat("radio", playCount = 40, explicitPlayCount = 0, radioPlayCount = 40)
        )
        val seeds = RecommendationEngine.pickSeeds(
            stats = stats,
            favorites = emptyList(),
            onboardingArtists = emptyList(),
            fallbackSongs = emptyList(),
            now = now,
            limit = 2
        )

        assertTrue(seeds.isEmpty())
    }

    @Test
    fun pickSeeds_usesExplicitPlay() {
        val stats = listOf(stat("explicit", explicitPlayCount = 3, radioPlayCount = 40))
        val seeds = RecommendationEngine.pickSeeds(
            stats = stats,
            favorites = emptyList(),
            onboardingArtists = emptyList(),
            fallbackSongs = emptyList(),
            now = now,
            limit = 2
        )

        assertEquals(listOf("explicit"), seeds.map { it.song.videoId })
    }

    @Test
    fun pickSeeds_usesFallbackSongForOnboardingArtist() {
        val fallback = song("fallback", artist = "Artis Baru")
        val seeds = RecommendationEngine.pickSeeds(
            stats = emptyList(),
            favorites = emptyList(),
            onboardingArtists = listOf("Artis Baru"),
            fallbackSongs = listOf(fallback),
            now = now,
            limit = 2
        )

        assertEquals(listOf("fallback"), seeds.map { it.song.videoId })
        assertEquals(0.55, seeds.first().weight, 0.0001)
    }

    @Test
    fun pickSeeds_usesGenreSeedsBeforeArtistPicks() {
        val genreA = song("genre-a", artist = "Genre A")
        val genreB = song("genre-b", artist = "Genre B")
        val artistSong = song("artist-song", artist = "Artis Pilihan")
        val seeds = RecommendationEngine.pickSeeds(
            stats = emptyList(),
            favorites = emptyList(),
            onboardingArtists = listOf("Artis Pilihan"),
            fallbackSongs = listOf(artistSong),
            now = now,
            limit = 3,
            genreSeeds = listOf(genreA, genreB)
        )

        assertEquals(listOf("genre-a", "genre-b", "artist-song"), seeds.map { it.song.videoId })
        assertEquals(0.50, seeds.first().weight, 0.0001)
    }

    @Test
    fun pickSeeds_keepsArtistSlotOnLowTier() {
        val genreA = song("genre-a", artist = "Genre A")
        val genreB = song("genre-b", artist = "Genre B")
        val artistSong = song("artist-song", artist = "Artis Pilihan")
        val seeds = RecommendationEngine.pickSeeds(
            stats = emptyList(),
            favorites = emptyList(),
            onboardingArtists = listOf("Artis Pilihan"),
            fallbackSongs = listOf(artistSong),
            now = now,
            limit = 2,
            genreSeeds = listOf(genreA, genreB)
        )

        assertEquals(listOf("genre-a", "artist-song"), seeds.map { it.song.videoId })
    }

    @Test
    fun pickSeeds_singleRemainingSlotPrefersGenreOverArtist() {
        val seeds = RecommendationEngine.pickSeeds(
            stats = listOf(stat("played", artist = "Artis Lain")),
            favorites = emptyList(),
            onboardingArtists = listOf("Artis Pilihan"),
            fallbackSongs = listOf(song("artist-song", artist = "Artis Pilihan")),
            now = now,
            limit = 2,
            genreSeeds = listOf(song("genre-a", artist = "Genre A"))
        )

        assertEquals(listOf("played", "genre-a"), seeds.map { it.song.videoId })
    }

    @Test
    fun mergeCandidates_combinesDuplicateSeedHits() {
        val a = RecommendationCandidate(song("a"), seedHits = 1, seedWeight = 0.3, positionScore = 0.2)
        val b = RecommendationCandidate(song("a"), seedHits = 2, seedWeight = 0.8, positionScore = 0.9)
        val merged = RecommendationEngine.mergeCandidates(listOf(a, b))

        assertEquals(1, merged.size)
        assertEquals(3, merged.first().seedHits)
        assertEquals(0.8, merged.first().seedWeight, 0.0001)
        assertEquals(0.9, merged.first().positionScore, 0.0001)
    }

    @Test
    fun rankCandidates_filtersHiddenAndOutOfRangeSongs() {
        val candidates = listOf(
            RecommendationCandidate(song("ok", artist = "Aman")),
            RecommendationCandidate(song("hidden", artist = "Aman")),
            RecommendationCandidate(song("artistHidden", artist = "Diblokir")),
            RecommendationCandidate(song("tooShort", artist = "Aman", durationSec = 30L)),
            RecommendationCandidate(song("tooLong", artist = "Aman", durationSec = 1_000L))
        )
        val result = RecommendationEngine.rankCandidates(
            candidates = candidates,
            artistScores = emptyMap(),
            hiddenSongs = setOf("hidden"),
            hiddenArtists = setOf("diblokir"),
            lastPlayedBySong = emptyMap(),
            discovery = DiscoveryLevel.BALANCED,
            now = now
        )

        assertEquals(listOf("ok"), result.map { it.videoId })
    }

    @Test
    fun rankCandidates_penalizesRecentlyPlayedSongs() {
        val fresh = RecommendationCandidate(song("fresh", artist = "A"), positionScore = 1.0)
        val old = RecommendationCandidate(song("old", artist = "B"), positionScore = 1.0)
        val result = RecommendationEngine.rankCandidates(
            candidates = listOf(fresh, old),
            artistScores = emptyMap(),
            hiddenSongs = emptySet(),
            hiddenArtists = emptySet(),
            lastPlayedBySong = mapOf("fresh" to now),
            discovery = DiscoveryLevel.BALANCED,
            now = now
        )

        assertEquals(listOf("old", "fresh"), result.map { it.videoId })
    }

    @Test
    fun rankCandidates_limitsEachArtistBeforeFillingRemainingSlots() {
        val candidates = listOf(
            RecommendationCandidate(song("a1", artist = "A")),
            RecommendationCandidate(song("a2", artist = "A")),
            RecommendationCandidate(song("a3", artist = "A")),
            RecommendationCandidate(song("b1", artist = "B")),
            RecommendationCandidate(song("b2", artist = "B"))
        )
        val result = RecommendationEngine.rankCandidates(
            candidates = candidates,
            artistScores = emptyMap(),
            hiddenSongs = emptySet(),
            hiddenArtists = emptySet(),
            lastPlayedBySong = emptyMap(),
            discovery = DiscoveryLevel.BALANCED,
            now = now,
            limit = 3
        )

        assertEquals(3, result.size)
        assertEquals(2, result.count { it.artist == "A" })
        assertEquals(1, result.count { it.artist == "B" })
    }

    @Test
    fun topSongs_andForgottenSongs_useDifferentRecencyWindows() {
        val recent = stat("recent", artist = "A", lastPlayedAt = now - day)
        val forgotten = stat("forgotten", artist = "B", lastPlayedAt = now - 40 * day)

        val top = RecommendationEngine.topSongs(listOf(recent, forgotten), emptySet(), now)
        val old = RecommendationEngine.forgottenSongs(listOf(recent, forgotten), emptySet(), now)

        assertEquals(listOf("recent", "forgotten"), top.map { it.videoId })
        assertEquals(listOf("forgotten"), old.map { it.videoId })
    }

    @Test
    fun topArtist_returnsTheStrongestArtist() {
        val stats = listOf(
            stat("a", artist = "Strong", playCount = 9),
            stat("b", artist = "Lemah", playCount = 1, skipped = 4, playedMs = 20_000L)
        )

        assertEquals("Strong", RecommendationEngine.topArtist(stats, emptySet(), now))
    }
}
