---
name: benchmark
description: Use when measuring Zyn UI performance on a device, or when a motion change needs evidence against the low-end frame budget.
---

# Benchmark the UI

Read `docs/PERFORMANCE.md` first; it holds the last results, device, and the
interpretation of what the numbers do and do not show.

## Prerequisites

- A signed release build. Debug numbers are not representative.
- The target device connected over adb.
- Playback running: the script refuses to start without an active media session
  (`state=PlaybackState {state=3`). Start a song manually first.
- Lite mode and the Animations toggle set to the profile being measured. Record
  which profile is active.

## Run

```bash
./gradlew assembleGithubRelease
adb -s <serial> install -r app/build/outputs/apk/github/release/app-github-release.apk
bash scripts/benchmark-ui.sh <serial>
```

The script warms the screens, then resets `dumpsys gfxinfo` per phase:

- tabs: 4 cycles of Home → Explore → Collection;
- player: 5 open/close cycles through the mini player and Back;
- songs: 10 `KEYCODE_MEDIA_NEXT` changes;
- cold start: 3 `am start -W` runs after force-stop;
- memory: `dumpsys meminfo`;
- audio: `logcat` checked for underruns.

Run each profile three times and use the median. Coordinates are derived from
`wm size` and `wm density`; a very different layout may need new taps.

## Profiles

- Lite: default below 3 GB RAM. Toggle it in Settings.
- Full: turn lite mode off in Settings.
- Off: turn Animations off. This is the composition baseline.

## Reading it

- The song phase is the motion-only measurement: it composes no new screen.
  Budget: no frame over 32 ms, jank below 10%.
- Tabs and player include screen composition and the navigation ripple. Their
  jank exists with animations off too; do not attribute it to motion without the
  Off baseline.
- P99 spikes above the budget are a finding, not noise to hide. Report the runs,
  not only the best one.

## Record

Update `docs/PERFORMANCE.md` with the device, profile, median and run values,
cold start, memory, and underruns. If a design decision came from the numbers
(for example dropping full-screen alpha in lite), note it there and in
`docs/MOTION.md`.
