package me.yoganata.zyn.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * Verifies an APK before offering it for installation.
 *
 * Three layers are checked: package name, `versionCode` matching release
 * metadata, and a signer certificate fingerprint equal to the running app.
 * This prevents another APK from being installed even when its name matches.
 */
object ApkVerifier {

    fun verify(context: Context, file: File, expected: UpdateInfo): Boolean {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }

        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
        if (archive.packageName != context.packageName) return false

        val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archive.versionCode.toLong()
        }
        if (archiveCode != expected.versionCode.toLong()) return false

        val archiveSigners = signerHashes(archive)
        val currentSigners = runCatching {
            signerHashes(pm.getPackageInfo(context.packageName, flags))
        }.getOrElse { emptySet() }

        return archiveSigners.isNotEmpty() && archiveSigners == currentSigners
    }

    private fun signerHashes(info: PackageInfo?): Set<String> {
        if (info == null) return emptySet()
        val signatures: Array<out Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo
            when {
                signing == null -> {
                    @Suppress("DEPRECATION")
                    info.signatures.orEmpty()
                }
                signing.hasMultipleSigners() -> signing.apkContentsSigners
                else -> signing.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures.orEmpty()
        }
        return signatures.mapTo(LinkedHashSet()) { signature ->
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
            digest.joinToString("") { byte ->
                "%02x".format(Locale.ROOT, byte.toInt() and 0xFF)
            }
        }
    }
}
