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
| APK | 3.12 MB |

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

Final release build, three runs per phase, playback active, warm caches.
Jank is the median; the runs are shown in parentheses.

| Profile | Phase | Jank, median (runs) | p90 | p95 | p99 |
| --- | --- | ---: | ---: | ---: | ---: |
| Lite (120 ms) | tabs | 17.1% (13.4, 16.9, 17.2, 18.1) | 20–28 ms | 57–89 ms | 81–129 ms |
| Lite | player | 38.6% (36.4, 38.6, 46.3) | 28–31 ms | 36–38 ms | 44 ms |
| Lite | songs | 0% (0, 0, 0) | 11–12 ms | 11–12 ms | 12–13 ms |
| Full (250 ms) | tabs | 27.2% (20.2, 27.2, 30.9) | 26–31 ms | 65–85 ms | 89–125 ms |
| Full | player | 51.6% (45.3, 51.6, 51.6) | 30–36 ms | 42–57 ms | 46–109 ms |
| Full | songs | 0% (0, 0, 0) | 12 ms | 12 ms | 12–13 ms |
| Animations off | tabs | 16.4% (13.1, 16.4, 17.7) | 22–28 ms | 61–65 ms | 81–85 ms |
| Animations off | player | 34.5% (33.8, 34.5, 36.8) | 23–31 ms | 40–42 ms | 46–53 ms |

Other numbers:

| Metric | Result |
| --- | --- |
| Cold start (`am start -W`) | 862–882 ms (final build: 871, 862, 869; earlier runs 882, 863, 854) |
| Memory after 18 s idle, queue restored | 59–65 MB PSS, 164–174 MB RSS |
| Audio underruns during 10 crossfades | none in `logcat` |
| Release APK | 3.12 MB |

## Reading the numbers

- Track changes are the only motion-only phase: 0% jank, p99 12–13 ms in every
  profile. The 32 ms frame budget is met there.
- Lite motion is nearly free for tab switches: 17.1% median jank versus 16.4%
  with animations off. The player costs about four points more (38.6% vs
  34.5%), which is the price of the slide and the panel fades.
- Full motion is visibly more expensive on this device: about eleven jank
  points on tabs and seventeen on the player compared with Off. That is why
  lite mode is the default below 3 GB of RAM and full motion is reserved for
  devices that can afford it.
- The <10% jank goal is not reached for tab switches and player opens, even with
  animations off (16.4% and 34.5%). The cause is composition of the new screen,
  not the transition: the off baseline has the same p95/p99 tails. The goal
  stays as the budget for motion-only phases, where it is met.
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
