<!-- markdownlint-disable MD041 -->
## What and why

<!-- What changed, and which problem it solves. Link the issue when there is
one. -->

## How it was tested

- [ ] `./gradlew testGithubDebugUnitTest`
- [ ] `./gradlew lintGithubDebug`
- [ ] `./gradlew detekt`
- [ ] `bash scripts/audit.sh`
- [ ] `bash scripts/check-docs.sh` (Markdown changes)
- Device and Android version:

## Checklist

- [ ] New or changed UI strings exist in both `values/strings.xml` and `values-en/strings.xml`.
- [ ] Docs and `AGENTS.md` are updated when behaviour or a convention changed.
- [ ] Performance impact is stated: RAM, APK size, startup, or jank.
- [ ] No APK, keystore, `local.properties`, or generated build output is included.
- [ ] The change is licensed under GPL-3.0, like the rest of the project.
