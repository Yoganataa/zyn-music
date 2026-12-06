---
name: personalization
description: Use when changing Zyn's "Untukmu" rows, play stats, recommendation seeds, radio queue, hidden recommendations, or the Home/personal caches.
---

# Personalization

Read the personalization section of `docs/ARCHITECTURE.md` and the invariants in
`AGENTS.md`. The model is local-only: no login, no server profile, no analytics.

## Signals

- `StatsRecorder` writes `song_stats`. `explicitPlayCount` counts deliberate
  plays (tap, play-all, play-next from a list). `radioPlayCount` counts
  autoplay/radio advances and skips.
- "Untukmu" seeds come only from explicit plays, selected genres, onboarding
  artists, and favorites, in that order. `RecommendationEngine.pickSeeds` must
  filter `explicitPlayCount > 0`; radio history may rank candidates, never pick
  a seed. With two seed slots, keep one for an artist pick when one can match.
- `GenreCatalog` maps stable ids to localized YouTube searches, never to
  hardcoded artists or songs. At most three genres are used, one search hit per
  genre, distinct artists, cached for 6 h in `MainViewModel`.
- Without any explicit signal the app must not show an empty section: Home falls
  back to "Sering diputar" / local quick picks (`songStatsDao.top`, then history)
  and "Pilihan untukmu" from the feed or chip.
- Hidden songs/artists update rows immediately and are undoable. There is no
  destructive fallback.

## Caches

- `HomeFeedCache` keeps the home feed and chips. It must not overwrite good songs
  with a chip-only or empty response. When YouTube returns no songs, Home uses
  the local quick picks.
- `PersonalHomeCache` keeps personal rows for 6 h (12 h in lite mode).
- After a new explicit play, rows refresh; do not require a process restart.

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

- Fresh install with no signals: "Pilihan untukmu" and "Sering diputar" are not
  empty; "Untukmu" is absent rather than empty.
- Save onboarding artists, play a song explicitly, then reload Home: "Untukmu"
  appears with related artists and never with radio-only seeds.
- Fresh install: pick genres, skip artists, and finish setup. "Untukmu" seeds
  from the selected genre searches, not from a bundled list.
- Radio autoplay alone must not create an "Untukmu" seed.
- Hidden item disappears, undo restores it.
- `./gradlew testGithubDebugUnitTest --tests me.yoganata.zyn.data.personalization.RecommendationEngineTest`
  and the personal cache tests pass.
