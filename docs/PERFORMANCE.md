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
| APK | 3.16 MB |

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

Run each profile three times after the warm-up. Jank is the share of frames
that missed the 16.6 ms deadline, as reported by the platform.

The phase includes everything the interaction triggers, including list
composition and the navigation ripple. It is therefore an upper bound for the
transition itself. The song phase is the cleanest motion-only measurement: it
changes the mini player and the player labels but composes no new screen.

## Results

Final release build with the floating navigation and device-aware setup, three
runs per phase, playback active, warm caches. Jank is the median; the runs are
shown in parentheses.

| Profile | Phase | Jank, median (runs) | p90 | p95 | p99 |
| --- | --- | ---: | ---: | ---: | ---: |
| Lite (120 ms) | tabs | 15.3% (12.3, 15.3, 22.5) | 18–28 ms | 48–53 ms | 65–77 ms |
| Lite | player | 36.5% (33.9, 36.5, 37.2) | 27–29 ms | 38–46 ms | 46–101 ms |
| Lite | songs | 0% (0, 0, 0) | 9 ms | 10 ms | 10 ms |
| Full (250 ms) | tabs | 32.9% (23.1, 32.9, 33.1) | 25–30 ms | 57–69 ms | 85–93 ms |
| Full | player | 42.4% (41.2, 42.4, 48.2) | 26–30 ms | 34–44 ms | 48–85 ms |
| Full | songs | 0% (0, 0, 0) | 9 ms | 9 ms | 9–10 ms |
| Animations off | tabs | 9.5% (7.1, 9.5, 15.0) | 13–27 ms | 42–53 ms | 65–73 ms |
| Animations off | player | 37.4% (35.6, 37.4, 37.9) | 25–34 ms | 38–44 ms | 48 ms |

Other numbers:

| Metric | Result |
| --- | --- |
| Cold start (`am start -W`) | 874–882 ms (874, 882, 879) |
| Memory after 18 s idle, queue restored | 55 MB PSS, 165 MB RSS |
| Audio underruns during the benchmark session | none in `logcat` |
| Release APK | 3.16 MB |

## Reading the numbers

- Track changes are the only motion-only phase: 0% jank, p99 9–10 ms in every
  profile. The 32 ms frame budget is met there.
- Lite tab switches cost about six jank points over animations off (15.3% vs
  9.5%): the 120 ms slide moves the whole tab content. The player is the same
  with motion off (36.5% vs 37.4%), so its cost is composition, not the slide.
- Full motion is visibly more expensive on this device: about twenty-three jank
  points on tabs and five on the player compared with Off. That is why lite
  mode is the default below 3 GB of RAM and full motion is reserved for devices
  that can afford it.
- The <10% jank goal is reached for tab switches only with animations off
  (9.5%); Lite is 15.3%, and player opens stay above it in every profile
  (36.5–42.4%). The player tail is composition of the artwork and the panels:
  the off baseline has the same p95/p99 tails. The goal stays as the budget for
  motion-only phases, where it is met.
- Lite uses an 8 dp slide without a full-screen fade; the fade was measured as
  the expensive part of the transition on this GPU. Small content still fades.
- The debug build is slower and is not representative. Always benchmark
  `githubRelease`.

## Limits

- `dumpsys gfxinfo` cannot separate one animation frame from the composition
  frame that starts it. A Perfetto trace is needed for per-frame attribution.
- One device, one Android version. Dynamic color and the themed icon need
  Android 12+ and were not in this run.
- The benchmark coordinates assume the screen size and density reported by the
  device; the script derives them, but a different layout may need new taps.
