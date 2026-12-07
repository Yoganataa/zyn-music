# Contributing

Thanks for helping improve Zyn. The project targets Android 7–10 devices with
2–3 GB of RAM, so changes that increase startup time, memory use, or jank need a
strong reason.

## Before you start

- Read `docs/ARCHITECTURE.md` and `AGENTS.md` for the architecture and
  project constraints.
- Open an issue or discussion before large changes.
- Do not add dependencies without explaining their impact on APK size and RAM.

## Build setup

```bash
./gradlew testGithubDebugUnitTest
./gradlew assembleGithubDebug
./gradlew lintGithubDebug
./gradlew detekt
bash scripts/audit.sh
bash scripts/check-docs.sh
```

Requires JDK 17+ and Android SDK platform 37.2 plus build-tools 37.

## Code style

- KDoc, comments, commit messages, and documentation are written in English.
  Indonesian is reserved for the default UI locale (`values/strings.xml`) and
  product copy that must stay Indonesian.
- Generic class and function names do not use a brand prefix. The Zyn brand is
  reserved for product identity: application ID, label, launcher assets,
  user-agent, and log tag.
- Add every UI string to `app/src/main/res/values/strings.xml` and
  `values-en/strings.xml` at the same time.
- Do not use `java.time` or APIs newer than minSdk 24 without a guard or
  desugaring.
- Pure logic (parsers, queue rules, recommendations, lyric timing) must stay
  free of Android APIs so it can be tested on the JVM.

## Testing

```bash
./gradlew testGithubDebugUnitTest
```

Add unit tests for new logic. Instrumented tests are not used yet. For UI
changes, mention the device and Android version used to verify the result.

## Documentation

- Follow `.agents/skills/docs/SKILL.md` for language, tone, and the changelog
  rules.
- Keep one home per fact. Link to the document that owns a rule instead of
  copying it.
- Update `AGENTS.md` in the same commit when a convention changes.
- Run `bash scripts/check-docs.sh` after changing a Markdown file.

## Pull requests

- Open an issue or discussion before a large change. Keep one topic per pull
  request.
- Explain the problem, the approach, and the performance impact.
- Make sure the build, tests, lint, detekt, audit, and docs check pass.
- Update the docs and `AGENTS.md` when behaviour or a convention changes.
- Do not include APKs, keystores, or `local.properties`.
- By submitting a contribution, you agree that it is licensed under GPL-3.0,
  like the rest of the project.
