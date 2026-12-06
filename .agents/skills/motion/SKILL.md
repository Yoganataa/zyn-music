---
name: motion
description: Use when adding, changing, or tuning a transition or animation in Zyn. Keeps the effect on the smallest surface and inside the low-end frame budget.
---

# Add or tune motion

Read `docs/MOTION.md` first, then `docs/PERFORMANCE.md` for the measured cost of
the last change. The short version is below.

## Rules

- Read `LocalMotion.current`; never hard-code a duration, delay, or dp distance.
- Full: 150/250/350 ms, 24 dp slide, scale 0.96. Lite: 100/120/150 ms, 8 dp
  slide, no scale and no full-screen alpha. Off: the same call sites, zero
  duration.
- Animate `graphicsLayer`, `AnimatedVisibility`, `AnimatedContent`, or
  `animateColorAsState`. Do not animate layout inside a `LazyColumn`.
- Keep `AnimatedContent` on the smallest changing piece. Do not wrap a whole
  screen, tab, or collection list: composing both sides doubled jank on the
  Redmi 4A (51% vs 17%).
- For a full-screen section switch, compose the incoming screen once and animate
  its alpha/slide. Lite skips the alpha layer.
- Stop position polling when paused or hidden. Keep it inside the small
  composable that draws the progress.
- Honor `Motion.enabled`; honor `LocalLiteMode` for image and poll budget. No
  blur, no Palette, no extra image loader.

## Procedure

1. Name the smallest surface that changes, not the screen around it.
2. Use `motion.spec(...)` and the token fields; `short` for exits,
   `medium`/`long` for entrances.
3. Add the transition to the motion table in `docs/MOTION.md`.
4. Install on the Redmi 4A and run `docs/TESTING.md`'s motion checks.
5. If it is over budget, shorten it or drop scale/fade in `Motion.Lite` first.
   Do not turn it off for lite mode.
6. When the numbers change, update `docs/PERFORMANCE.md` and the short version at
   the end of `docs/MOTION.md`.

## Confirm

- Toggle Animations off: the UI still works and nothing animates.
- Toggle lite mode: transitions still run, shorter and without scale.
- Track change: cover, title, artist, and gradient crossfade; the old cover stays
  until the new one decodes.
- No new `tween(300)` literals in `ui/`.
