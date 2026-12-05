package me.yoganata.zyn.data.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Update APK downloader with a size cap, progress, and verification.
 *
 * Downloads are stored in `cacheDir/updates` using a `.tmp` file so an
 * interrupted transfer is never treated as a final APK. The temporary file is
 * deleted on failure and cancellation.
 */
object UpdateDownloader {

    private const val MAX_APK_BYTES = 80L * 1024L * 1024L
    private const val BUFFER_BYTES = 64 * 1024

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "updates")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Cannot create update directory")
        }

        val target = File(directory, info.apkName)
        val temporary = File(directory, "${info.apkName}.tmp")
        temporary.delete()

        try {
            val request = Request.Builder()
                .url(UpdateChecker.assetUrl(info.apkName))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body
                val totalBytes = body.contentLength()
                if (totalBytes > MAX_APK_BYTES) throw IOException("APK too large")

                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastPercent = -1

                body.byteStream().use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw IOException("APK too large")
                            }
                            val progress = if (totalBytes > 0L) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val percent = (progress * 100).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(progress)
                            }
                        }
                    }
                }

                val actualHash = digest.digest().joinToString("") { byte ->
                    "%02x".format(Locale.ROOT, byte.toInt() and 0xFF)
                }
                if (!actualHash.equals(info.sha256, ignoreCase = true)) {
                    throw IOException("SHA-256 mismatch")
                }
                if (!ApkVerifier.verify(context, temporary, info)) {
                    throw IOException("APK failed verification")
                }

                if (target.exists()) target.delete()
                if (!temporary.renameTo(target)) {
                    throw IOException("Cannot save APK")
                }
                onProgress(1f)
                target
            }
        } catch (throwable: Throwable) {
            temporary.delete()
            throw throwable
        }
    }
}
