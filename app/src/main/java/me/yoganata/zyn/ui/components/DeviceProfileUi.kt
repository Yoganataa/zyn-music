package me.yoganata.zyn.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.local.DeviceTier

/** Localized tier label shared by setup and Settings. */
@Composable
fun deviceTierLabel(tier: DeviceTier): String = stringResource(
    when (tier) {
        DeviceTier.LOW -> R.string.device_tier_low
        DeviceTier.MID -> R.string.device_tier_mid
        DeviceTier.HIGH -> R.string.device_tier_high
        DeviceTier.FLAGSHIP -> R.string.device_tier_flagship
    }
)

/** One-line tier, RAM, and core summary. */
@Composable
fun deviceProfileSummary(profile: DeviceProfile): String {
    val ramGb = (profile.totalRamBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
    return stringResource(
        R.string.device_profile_summary,
        deviceTierLabel(profile.tier),
        ramGb,
        profile.cores
    )
}
