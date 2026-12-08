# Performance

Measured on the low-end target device with the signed release build. Debug
builds are not representative; they are slower during screen composition.

## Device

| | |
| --- | --- |
| Device | Redmi 4A (2016) |
| OS | Android 10 |
| Screen | 720 × 1280, 280 dpi |
| RAM | 1.87 GB (lite mode on by default) |
| Build | `githubRelease`, R8, signed, version 0.1.0 |
| APK | 3.2 MB |

## Method

`scripts/benchmark-ui.sh <serial>` with playback running:

- Warm-up: two tab cycles, one player open/close, one track change.
- Phases, each after `dumpsys gfxinfo <pkg> reset`:
  - tabs: 4 cycles of Home → Explore → Collection (12 switches);
  - player: 5 open/close cycles through the mini player and Back;
  - songs: 10 `KEYCODE_MEDIA_NEXT` changes while playing.
- `dumpsys gfxinfo` gives frame count, janky %, and p50/p90/p95/p99.
- Cold start: `am force-stop` then `am start -W`, three runs.
- Memory: `dumpsys meminfo` after the app settles.
- Audio: `logcat` checked for underruns during the song phase.

Run each profile three times after the warm-up, with the screen kept on and the
device on USB power. Jank is the share of frames that missed the 16.6 ms
deadline, as reported by the platform. Record the active profile and the app
data state: a filled library changes what Home composes.

The phase includes everything the interaction triggers, including list
composition and the navigation ripple. It is therefore an upper bound for the
transition itself. The song phase is the cleanest motion-only measurement: it
changes the mini player and the player labels but composes no new screen. When
the personalization refresh lands during that phase, the run mixes playback
with Home recomposition; keep it in the set and say so.

## Results

Final 0.1.0 release build, three runs per phase after a reboot, playback
active, USB powered, warm caches, default lite mode unless noted. The app had
been used: personal rows and a radio queue were populated. Jank is the median;
the runs are shown in parentheses. Percentiles are the range across the runs
used for the median.

| Profile | Phase | Jank, median (runs) | p90 | p95 | p99 |
| --- | --- | ---: | ---: | ---: | ---: |
| Lite (120 ms) | tabs | 24.6% (25.7, 24.6, 18.2) | 27–29 ms | 101–113 ms | 150 ms |
| Lite | player | 60.3% (55.1, 64.2, 60.3) | 32–34 ms | 48–57 ms | 61–73 ms |
| Lite | songs | 0% (0, 0, 25.0) | 10–11 ms | 10–11 ms | 11 ms |
| Full (250 ms) | tabs | 42.2% (42.2, 39.1, 51.2) | 32–48 ms | 97–109 ms | 150 ms |
| Full | player | 58.6% (58.6, 55.4, 61.0) | 30–34 ms | 36–48 ms | 61–65 ms |
| Full | songs | 0% (0, 0, 25.9) | 11–12 ms | 11–12 ms | 11–12 ms |
| Animations off | tabs | 15.5% (16.7, 15.4, 15.5) | 53–69 ms | 109–121 ms | 150 ms |
| Animations off | player | 71.2% (77.7, 57.5, 71.2) | 32–34 ms | 48–53 ms | 61–73 ms |
| Animations off | songs | 0% (0, 0, 25.6) | 10–11 ms | 10–11 ms | 11 ms |

The 25% song runs are not noise: the third run in every batch caught the
personalization refresh, which recomputes Home rows after three new plays (at
most one attempt every five minutes). Those runs are separated here; the songs
percentiles in the table above are from the two 0% runs.

| Profile | Songs jank | p90 | p95 | p99 |
| --- | ---: | ---: | ---: | ---: |
| Lite | 25.0% | 46 ms | 53 ms | 85 ms |
| Full | 25.9% | 53 ms | 57 ms | 73 ms |
| Animations off | 25.6% | 36 ms | 77 ms | 85 ms, one underrun |

Other numbers:

| Metric | Result |
| --- | --- |
| Cold start (`am start -W`) | 815–888 ms; per-run medians 832–851 ms (nine starts) |
| Memory after the cold start settles | 45–47 MB PSS, 160–167 MB RSS typical; 59–61 MB PSS, 170–182 MB RSS after a refresh |
| Audio underruns | none in eight runs; one in the animations-off refresh run |
| Release APK | 3.2 MB |

### 0.1.1 re-check

The 0.1.1 build was measured twice on the same Redmi 4A (no reboot, lite profile,
playback running, personal and K-Pop genre rows filled): tabs 16.6% and 19.7%,
player 65.0% and 54.3%, song changes 0% in both, cold start 837–855 ms, and
49–50 MB PSS. Both runs stay inside the 0.1.0 ranges, so the new seed mix,
Explore mood grid, and paged artist picker did not add measurable jank. This
re-check ran twice instead of the three runs used above.

## Reading the numbers

- Track changes are the only motion-free phase and stay at 0% jank in two runs
  per profile, p99 11–12 ms. The personalization refresh costs about 25% jank,
  p99 73–85 ms, and one audio underrun while it runs. Recommendation work still
  competes with playback on this device; the five-minute cooldown limits it to
  one attempt per five minutes.
- Tab switches cost 15.5% jank with motion off, 24.6% in lite, and 42.2% in
  full. Lite adds about nine points over off, full about twenty-seven: the
  whole tab content moves while the floating dock stays composed. The earlier
  table measured 9.5%, 15.3%, and 32.9% before the dock and with a smaller
  library, so the two are not directly comparable.
- Player opens are 58.6–71.2% jank in every profile. The share is not
  comparable across profiles: animations off leaves only 130 frames (71.2% of
  them janky), while lite and full add cheap animation frames that lower the
  share (156–191 frames). The player composition is the cost, not the slide or
  fade. The player source is unchanged from the earlier 36.5–42.4% run, but the
  surrounding dock, the queue, and the filled personal rows are different.
- The <10% jank goal is met only by track changes. Tab switches are 15.5% at
  best (animations off) and 24.6% in lite; player opens are far above the goal
  in every profile. Treat 10% as the motion budget, not the current navigation
  result.
- Full motion costs about eighteen jank points on tabs compared with lite
  (42.2% vs 24.6%). The player opens are within three points of each other, so
  the motion tokens are not the player's problem.
- Cold start is 815–888 ms with per-run medians of 832–851 ms, close to the
  earlier 874–882 ms.
- The debug build is slower and is not representative. Always benchmark
  `githubRelease`.

## Limits

- `dumpsys gfxinfo` cannot separate one animation frame from the composition
  frame that starts it. A Perfetto trace is needed for per-frame attribution.
- One device, one Android version. Dynamic color and the themed icon need
  Android 12+ and were not in this run.
- The app state is part of the result. This run had a filled library, personal
  rows, and a radio queue; a fresh install has less to compose on Home. The
  personalization refresh is a real background cost, not a benchmark artifact.
- The benchmark coordinates assume the screen size and density reported by the
  device; the script derives them, but a different layout may need new taps.
