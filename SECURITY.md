# Security Policy

## Supported versions

Only the latest stable release receives security fixes. The first public
release is **0.1.x**.

## Reporting a vulnerability

Do not open a public issue for security problems. Use the **Report a
vulnerability** feature on the repository's Security tab:

<https://github.com/Yoganataa/zyn-music/security/advisories/new>

Include the app version, Android version, reproduction steps, and the potential
impact. Reports are reviewed before details are published.

## Application security notes

- Update APKs are verified with SHA-256, package name, `versionCode`, and the
  same signing certificate as the installed app.
- `android:allowBackup` is disabled and cleartext HTTP is rejected.
- The `fdroid` build does not include `REQUEST_INSTALL_PACKAGES` and does not
  show the update checker.
- There are no accounts, analytics, or third-party tracking. Personalization
  runs on the device.
- The release signing key is never stored in the repository. CI reads it from
  repository secrets.
