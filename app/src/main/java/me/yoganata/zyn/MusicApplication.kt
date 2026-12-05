package me.yoganata.zyn

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import me.yoganata.zyn.data.local.AppDatabase
import me.yoganata.zyn.data.local.HomeFeedCache
import me.yoganata.zyn.data.local.OfflineManager
import me.yoganata.zyn.data.local.PersonalHomeCache
import me.yoganata.zyn.data.local.QueueStore
import me.yoganata.zyn.data.local.StatsRecorder
import me.yoganata.zyn.data.local.AppPreferences
import me.yoganata.zyn.data.remote.InnerTubeClient
import okio.Path.Companion.toPath

/**
 * Main [Application] class for Zyn (`me.yoganata.zyn`).
 *
 * Uses lazy initialization so the database, preferences, and network client are
 * allocated only when needed, keeping startup fast on 2–3 GB RAM devices.
 *
 * Image caches are bounded instead of following a percentage of device RAM:
 * 16 MB memory and 64 MB disk. The disk cap is intentionally smaller than the
 * original design (150 MB) because target devices have limited storage and RAM.
 */
class MusicApplication : Application(), SingletonImageLoader.Factory {

    /** Single Coil loader, also used to read cache size and clear caches. */
    val imageLoader: ImageLoader by lazy { buildImageLoader(this) }

    override fun newImageLoader(context: Context): ImageLoader = imageLoader

    private fun buildImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .crossfade(false)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(IMAGE_MEMORY_CACHE_BYTES)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil3_disk_cache").absolutePath.toPath())
                    .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                    .build()
            }
            .build()

    /** Current image cache size on disk, in bytes. */
    fun imageCacheSizeBytes(): Long = imageLoader.diskCache?.size ?: 0L

    /** Maximum image cache size on disk, in bytes. */
    fun imageCacheMaxBytes(): Long = imageLoader.diskCache?.maxSize ?: IMAGE_DISK_CACHE_BYTES

    /** Clears memory and disk caches; images are downloaded again when needed. */
    fun clearImageCaches() {
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()
    }

    /** Local Room database singleton. */
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    /** Lightweight `SharedPreferences` preferences. */
    val preferences: AppPreferences by lazy { AppPreferences(this) }

    /** Queue snapshot storage so playback can resume after process death. */
    val queueStore: QueueStore by lazy { QueueStore(this) }

    /** Home song cache so the list paints immediately on launch. */
    val homeFeedCache: HomeFeedCache by lazy { HomeFeedCache(this) }

    /** Personal recommendation rows, separate from the generic Home feed. */
    val personalHomeCache: PersonalHomeCache by lazy { PersonalHomeCache(this) }

    /** Sequential playback stats writer for local personalization. */
    val statsRecorder: StatsRecorder by lazy {
        StatsRecorder(database.songStatsDao(), appScope)
    }

    /**
     * Process scope for queue snapshot writes. It is separate from `viewModelScope`
     * so the final save still completes when the activity closes.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Anonymous InnerTube client built on `OkHttp` + `org.json`. */
    val innerTube: InnerTubeClient by lazy {
        InnerTubeClient(contentLanguage = { preferences.appLanguage.code })
    }

    /** Audio download manager for offline playback. */
    val offlineManager: OfflineManager by lazy {
        OfflineManager(this, database.offlineDao(), innerTube)
    }

    private companion object {
        const val IMAGE_MEMORY_CACHE_BYTES = 16L * 1024L * 1024L
        const val IMAGE_DISK_CACHE_BYTES = 64L * 1024L * 1024L
    }
}
