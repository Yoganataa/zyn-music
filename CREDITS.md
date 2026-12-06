# Credits and Attribution

Zyn is an independent project. The app name, logo, and source code were created
for this project. No code was copied from other projects.

## Libraries

| Library | License | Used for |
| --- | --- | --- |
| Kotlin, Kotlin Coroutines | Apache-2.0 | Language and concurrency |
| AndroidX Core, Lifecycle, Activity | Apache-2.0 | Android application foundation |
| Jetpack Compose, Material 3, Material Icons | Apache-2.0 | User interface |
| AndroidX Media3 (ExoPlayer, Session) | Apache-2.0 | Audio playback and media session |
| AndroidX Room | Apache-2.0 | Local database |
| Coil 3 | Apache-2.0 | Image loading |
| OkHttp | Apache-2.0 | HTTP client |
| org.json | JSON License | JVM test dependency only |

Full license texts are available in each library's repository and inside the
APK under `META-INF`.

## Services and data

- **YouTube Music / InnerTube** — search, home, and playback interfaces without
  login. Zyn is not affiliated with YouTube or Google. Brands and content remain
  the property of their owners.
- **LRCLIB** (`lrclib.net`) — source of plain and synchronized lyrics. Lyric
  copyrights remain with their authors and rights holders.
- **GitHub Releases** — APK distribution and update metadata.

## Design inspiration

Product flows, locale-aware InnerTube handling, gapless/crossfade transition
design, and some interaction patterns were studied from open-source music
players such as **Mochy**, **Metrolist**, and **InnerTune**. Those projects are
licensed under GPL-3.0, and no code, assets, or text from them were copied into
Zyn. The Zyn implementation was
written from scratch to fit the 2–3 GB RAM and no-login constraints.

## Tooling

- The baseline profile was collected from the app's own use on a test device.
- The launcher icon and Z logo were drawn specifically for this project.
