package me.yoganata.zyn.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.data.remote.InnerTubeClient
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Manages offline audio downloads and deletion in the app's internal storage.
 *
 * @param context Application context used to access `filesDir`.
 * @param offlineDao DAO storing offline song metadata.
 * @param innerTube InnerTube client used to resolve audio stream URLs.
 */
class OfflineManager(
    context: Context,
    private val offlineDao: OfflineDao,
    private val innerTube: InnerTubeClient
) {
    private val offlineDir = File(context.filesDir, "offline").apply {
        mkdirs()
        // A process death leaves the half-written file behind; nothing is
        // downloading when this constructor runs, so it can always go.
        listFiles().orEmpty().filter { it.extension == "tmp" }.forEach { it.delete() }
    }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Downloads the audio stream for [song] and stores it in `files/offline`.
     *
     * @param song Song to download.
     * @param targetBitrateBps Target audio stream bitrate.
     * @param onProgress Progress callback 0f–1f, invoked from an IO thread.
     */
    suspend fun downloadSong(
        song: Song,
        targetBitrateBps: Int = 128_000,
        onProgress: (Float) -> Unit = {}
    ): Unit = withContext(Dispatchers.IO) {
        val streamUrl = innerTube.resolveAudioStreamUrl(song.videoId, targetBitrateBps)
        val targetFile = File(offlineDir, "${song.videoId}.audio")
        val tempFile = File(offlineDir, "${song.videoId}.tmp")

        try {
            val request = Request.Builder().url(streamUrl).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Download failed (${response.code})")
                val body = response.body
                val totalBytes = body.contentLength()
                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var copied = 0L
                        var lastPercent = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0) {
                                val percent = ((copied * 100) / totalBytes).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent / 100f)
                                }
                            }
                        }
                    }
                }
            }
            if (targetFile.exists() && !targetFile.delete()) {
                error("Could not replace the old file")
            }
            if (!tempFile.renameTo(targetFile)) error("Could not save the audio file")
            onProgress(1f)

            offlineDao.insert(song.toOfflineEntity(targetFile.absolutePath))
        } finally {
            tempFile.delete()
        }
    }

    /**
     * Sizes of the finished downloads, keyed by `videoId`, for the download
     * manager. Temporary files still being written are left out.
     */
    suspend fun storageByVideoId(): Map<String, Long> = withContext(Dispatchers.IO) {
        offlineDir.listFiles().orEmpty()
            .filter { it.isFile && it.extension == "audio" }
            .associate { it.nameWithoutExtension to it.length() }
    }

    /**
     * Deletes every downloaded file and offline index row.
     */
    suspend fun removeAll() = withContext(Dispatchers.IO) {
        offlineDir.listFiles().orEmpty().forEach { it.delete() }
        offlineDao.deleteAll()
    }

    /**
     * Deletes the local audio file and offline database entry for [videoId].
     */
    suspend fun removeOffline(videoId: String) = withContext(Dispatchers.IO) {
        offlineDao.getLocalPath(videoId)?.let { path ->
            File(path).takeIf { it.exists() }?.delete()
        }
        offlineDao.delete(videoId)
    }
}
