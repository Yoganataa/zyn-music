---
name: personalization
description: Use when changing Zyn's "Untukmu" rows, play stats, recommendation seeds, genre/artist rows, radio queue, hidden recommendations, or the Home/personal caches.
---

# Personalization

Read the personalization section of `docs/ARCHITECTURE.md` and the invariants in
`AGENTS.md`. The model is local-only: no login, no server profile, no analytics.

## Signals

- `StatsRecorder` writes `song_stats`. `explicitPlayCount` counts deliberate
  plays (tap, play-all, play-next from a list). `radioPlayCount` counts
  autoplay/radio advances and skips.
- `RecommendationEngine.pickSeeds` mixes recent explicit plays, all-time top
  explicit plays, and favorites per `seedMix`: 1/1/1 on Low, 2/1/1 on Mid, and
  2/2/2 from 6 slots. It must filter `explicitPlayCount > 0`; radio history may
  rank candidates, never pick a seed. `personalSeedLimit` is 3 (Low), 4 (Mid),
  6 (High/Flagship).
- Selected genres and onboarding artists are cold-start signals only. While no
  explicit play and no favorite exists, they fill the seed budget and keep one
  slot for an artist pick. Once history exists they only produce their own rows
  (`PersonalRowIds.GENRE`, `PersonalRowIds.ARTIST`), so they cannot crowd out
  the history mix.
- `PersonalHomeCoordinator` owns row assembly. Quick Picks come from
  `SongStatsDao.topSince` over 30 days; genre rows use `GenreCatalog` localized
  searches; artist rows use the picked artists plus the top artist from history.
  Covers are shared from cached searches; the coordinator has no UI state.
- `GenreCatalog` maps stable ids to localized YouTube searches, never to
  hardcoded artists or songs. At most three genre rows (two in lite mode), one
  search hit per genre, distinct artists.
- Without any explicit signal the app must not show an empty section: Home shows
  local Quick Picks and the YouTube feed (labeled "Dari YouTube Music", never as
  personalization).
- A personalization refresh is deferred while audio plays and runs when playback
  pauses, so row rebuilds do not compete with ExoPlayer on 2 GB devices.
- Hidden songs/artists update rows immediately and are undoable. There is no
  destructive fallback.

## Caches

- `HomeFeedCache` keeps the home feed and chips. It must not overwrite good songs
  with a chip-only or empty response. When YouTube returns no songs, Home uses
  the local quick picks.
- `PersonalHomeCache` version 2 keeps personal rows, including the genre id, for
  6 h (12 h in lite mode). Genre and artist searches are cached in memory for
  6 h and 12 h.
- After a new explicit play, rows refresh; do not require a process restart.
  Changing genres or artists must clear the old rows immediately.

## Radio

- A new explicit song resets the radio chain and drops stale `RADIO` entries
  after it. Auto-advance keeps the chain; a user jump reseeds it.
- `playAll` replaces the queue and resets the chain. The chain fills up to 60
  songs and appends when 3 remain.
- Keep the pure rules in `QueueOps`/`QueueNavigator` and test them in JVM tests.

## Debug on the device

```bash
adb shell "run-as me.yoganata.zyn sqlite3 databases/zyn_local.db \
  'SELECT videoId, explicitPlayCount, radioPlayCount FROM song_stats ORDER BY explicitPlayCount DESC LIMIT 10;'"
adb shell "run-as me.yoganata.zyn sqlite3 databases/zyn_local.db \
  'SELECT * FROM hidden_recommendations;'"
```

For caches and settings, read `shared_prefs/zyn_prefs.xml` and the cache files in
`filesDir`. Do not rename `zyn_local.db`, `zyn_prefs`, `zyn_home_cache`, or
`zyn_personal_cache` without a migration.

## Verify

- Fresh install with no signals: Quick Picks and the YouTube feed (labeled "Dari
  YouTube Music") are not empty; "Untukmu" is absent rather than empty.
- Fresh install: pick genres, skip artists, and finish setup. "Untukmu" seeds
  from the selected genre searches and genre rows show, not from a bundled list.
- Pick one artist on Low: at least one seed must still come from that artist.
- Play a song explicitly, then reload Home: "Untukmu" uses the history mix and
  never a radio-only seed; genre and artist rows keep their own ids.
- Changing genres or artists replaces the old personal rows on the next load.
- Radio autoplay alone must not create a seed.
- Hidden item disappears, undo restores it.
- `./gradlew testGithubDebugUnitTest --tests me.yoganata.zyn.data.personalization.RecommendationEngineTest`
  and the personal cache tests pass.
