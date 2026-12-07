# Motion

Zyn keeps transitions on every device, including lite mode. Lite mode shortens
them and drops scale; it never turns them off. The user can still disable motion
in Settings, and that choice wins.

## Tokens

`ui/theme/Motion.kt` owns the only durations and distances the UI uses.

| Profile | short | medium | long | slide | scale |
| --- | ---: | ---: | ---: | ---: | ---: |
| Full | 150 ms | 250 ms | 350 ms | 24 dp | 0.96 |
| Lite | 100 ms | 120 ms | 150 ms | 8 dp | none |
| Off | 0 | 0 | 0 | 0 | none |

Easing is Material 3 emphasized (`MotionEasing`, `MotionEasingAccelerate`).
`LocalMotion` is provided once in `MainScreen`; components read it instead of
hard-coding a duration. `Motion.Off` keeps the same call sites, so turning
animations off does not fork the UI.

## Surfaces

| Surface | Effect | Notes |
| --- | --- | --- |
| Home / Explore / Collection | Full: fade + 24 dp shift; Lite: 8 dp shift | The new tab is composed once; the outgoing tab is not retained. |
| Player open / close | slide up + fade + light scale | Full screen overlay outside the `Scaffold`. |
| Mini player | slide + fade + vertical expand | Grows the top of the floating dock when the queue has a track; the list bottom inset animates with it. |
| Track change | cover, title, artist, and gradient crossfade | The old cover stays until the new one is decoded. |
| Player panels (queue, lyrics, related) | fade + 4% scale | Only the panel content animates, not the screen. |
| Settings | slide from the right + fade | |
| Setup / onboarding | overlay slide up + fade; steps slide + fade | Only the overlay and the step content animate; the header and actions stay put. |
| Collection sections and playlist detail | same as tabs | Scroll positions are kept by a `SaveableStateHolder`. |
| Search results | header crossfade + item fade | `Modifier.animateItem` on the lazy items. |
| Active song row | background color, 200 ms | `animateColorAsState`. |
| Mood mix shelf | expand + fade | |

## Rules

- Animate with `graphicsLayer`, `AnimatedVisibility`, `AnimatedContent`, or
  `animateColorAsState`; never animate layout inside a `LazyColumn`.
- Keep `AnimatedContent` on the smallest changing piece. Do not wrap an entire
  tab in it: evaluated on the Redmi 4A, keeping both tabs composed doubled the
  frames and the jank (51% vs 28% with a single-composition fade).
- Use `Motion.spec` or the token fields. A literal `tween(300)` is a bug.
- Stop position polling when the player is hidden or paused. The mini player and
  wave seek bar poll only inside their own composables.
- No blur, no Palette, no extra image loader. The gradient still comes from
  `ArtworkColorExtractor`.
- Off means off: do not run animations when `Motion.enabled` is false.
- Full-screen alpha is a Full-profile effect. On lite devices a full-screen
  alpha layer costs more than the slide itself, so lite shifts the incoming
  screen and skips the fade. Small panels and the player still fade.

## Adding or tuning a transition

1. Pick the smallest surface that changes, not the screen around it.
2. Use `LocalMotion.current`; choose `short` for exits and `medium`/`long` for
   entrances.
3. Run `scripts/benchmark-ui.sh <serial>` on the Redmi 4A and compare with the
   numbers in `docs/PERFORMANCE.md`.
4. If a transition is over budget, shorten it or drop scale/slide in `Motion.Lite`
   first. Do not disable it for lite mode.
5. Update this table and `PERFORMANCE.md` when a surface changes.

## Verification

`docs/PERFORMANCE.md` has the device, methodology, and measured jank. The short
version: track changes stay at 0% jank (p99 11 ms) unless the personalization
refresh lands; tab switches cost 24.6% in lite and 42.2% in full; opening the
player is dominated by composition (58.6–71.2%) and does not improve with
motion off. Lite is about eighteen points cheaper on tabs, not on the player.
