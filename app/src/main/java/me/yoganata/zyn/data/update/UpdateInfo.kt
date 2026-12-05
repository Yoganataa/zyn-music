package me.yoganata.zyn.data.update

/**
 * Release metadata read from `version.json` in GitHub Releases.
 *
 * [sha256] is required and is used to ensure the downloaded APK file has not
 * changed in transit.
 */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkName: String,
    val sha256: String,
    val notes: String
)
