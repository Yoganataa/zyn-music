package me.yoganata.zyn.data.local

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * Coarse hardware class used to pick a UI and memory budget.
 *
 * The classification is intentionally simple: RAM decides the tier and CPU
 * cores are only shown to the user. [DeviceTier.LOW] is also forced when Android
 * reports a low-RAM device, so an unusually generous 4 GB Android Go phone
 * does not accidentally receive the full image budget.
 */
enum class DeviceTier {
    LOW,
    MID,
    HIGH,
    FLAGSHIP
}

/**
 * Detected device budget. Computed once per process and never persisted, so a
 * system update that changes the low-RAM flag is picked up on the next launch.
 *
 * @property tier Coarse device class.
 * @property totalRamBytes Total physical memory reported by Android.
 * @property cores Logical CPU cores, used for the setup summary.
 * @property model Marketing model name, used in onboarding and Settings.
 * @property lowRamDevice Android's own low-RAM flag.
 */
data class DeviceProfile(
    val tier: DeviceTier,
    val totalRamBytes: Long,
    val cores: Int,
    val model: String,
    val lowRamDevice: Boolean
) {
    /** Lite mode is the safe default only on the Low tier. */
    val liteByDefault: Boolean get() = tier == DeviceTier.LOW

    /** Default cover decode cap before the lite mode cap. */
    val defaultCoverQuality: CoverQuality
        get() = when (tier) {
            DeviceTier.LOW, DeviceTier.MID -> CoverQuality.MEDIUM
            DeviceTier.HIGH, DeviceTier.FLAGSHIP -> CoverQuality.HIGH
        }

    /** Thumbnail cap the first run will actually use after the lite mode cap. */
    val defaultThumbnailPx: Int
        get() = if (liteByDefault) {
            minOf(defaultCoverQuality.maxDecodePx, CoverQuality.LOW.maxDecodePx)
        } else {
            defaultCoverQuality.maxDecodePx
        }

    /** Coil memory cache budget for this tier. */
    val imageMemoryCacheBytes: Long
        get() = when (tier) {
            DeviceTier.LOW, DeviceTier.MID -> 16L * MIB
            DeviceTier.HIGH -> 24L * MIB
            DeviceTier.FLAGSHIP -> 32L * MIB
        }

    /** Coil disk cache budget for this tier. */
    val imageDiskCacheBytes: Long
        get() = when (tier) {
            DeviceTier.LOW, DeviceTier.MID -> 64L * MIB
            DeviceTier.HIGH -> 96L * MIB
            DeviceTier.FLAGSHIP -> 128L * MIB
        }

    /** Maximum radio seeds used to build the local "For you" row. */
    val personalSeedLimit: Int
        get() = when (tier) {
            DeviceTier.LOW -> 2
            DeviceTier.MID -> 3
            DeviceTier.HIGH, DeviceTier.FLAGSHIP -> 4
        }

    /** Extra shadow depth for floating chrome; the Low tier uses a border instead. */
    val navShadowDp: Int
        get() = when (tier) {
            DeviceTier.LOW -> 0
            DeviceTier.MID -> 2
            DeviceTier.HIGH -> 4
            DeviceTier.FLAGSHIP -> 6
        }

    companion object {
        private const val GIB = 1024L * 1024L * 1024L
        private const val MIB = 1024L * 1024L

        // RAM thresholds in tenths of a GiB, matching marketed 3/6/12 GB devices
        // even though Android reports the usable total slightly lower.
        private const val LOW_MAX_TENTHS = 32L
        private const val MID_MAX_TENTHS = 62L
        private const val HIGH_MAX_TENTHS = 102L

        /** Pure classifier so it can be unit-tested without Android. */
        fun classify(totalRamBytes: Long, lowRamDevice: Boolean): DeviceTier {
            val ramTenths = if (totalRamBytes > 0L) {
                totalRamBytes * 10L / GIB
            } else {
                0L
            }
            return when {
                lowRamDevice || ramTenths <= LOW_MAX_TENTHS -> DeviceTier.LOW
                ramTenths <= MID_MAX_TENTHS -> DeviceTier.MID
                ramTenths <= HIGH_MAX_TENTHS -> DeviceTier.HIGH
                else -> DeviceTier.FLAGSHIP
            }
        }

        /** Reads the device budget once; a failed read falls back to the Low tier. */
        fun detect(context: Context): DeviceProfile {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val info = ActivityManager.MemoryInfo()
            val totalRam = runCatching {
                manager?.getMemoryInfo(info)
                info.totalMem
            }.getOrDefault(0L)
            val lowRam = runCatching {
                manager?.isLowRamDevice == true
            }.getOrDefault(false)
            return DeviceProfile(
                tier = classify(totalRam, lowRam),
                totalRamBytes = totalRam,
                cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
                model = Build.MODEL?.trim().orEmpty(),
                lowRamDevice = lowRam
            )
        }
    }
}
