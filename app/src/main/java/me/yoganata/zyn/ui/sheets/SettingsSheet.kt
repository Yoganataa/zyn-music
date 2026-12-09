package me.yoganata.zyn.ui.sheets

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.BuildConfig
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.AppLanguage
import me.yoganata.zyn.data.local.AudioQuality
import me.yoganata.zyn.data.local.CoverQuality
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.local.TransitionMode
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.ui.PlayerUiState
import me.yoganata.zyn.ui.components.deviceProfileSummary
import java.util.Locale

/**
 * Full Settings screen from the design: Playback, Appearance & language, Storage,
 * Personalization, and About. Every switch and segmented control is wired to a
 * preference that the UI and playback actually use.
 */
@Composable
fun SettingsScreen(
    state: PlayerUiState,
    deviceProfile: DeviceProfile,
    imageCacheBytes: Long,
    imageCacheMaxBytes: Long,
    hiddenArtists: List<String>,
    onToggleLiteMode: (Boolean) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onToggleKaraoke: (Boolean) -> Unit,
    onSelectCoverQuality: (CoverQuality) -> Unit,
    onSelectQuality: (AudioQuality) -> Unit,
    onSelectTransition: (TransitionMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onTogglePersonalization: (Boolean) -> Unit,
    onSelectDiscovery: (DiscoveryLevel) -> Unit,
    onOpenArtistPicker: () -> Unit,
    onOpenGenrePicker: () -> Unit,
    onRemoveHiddenArtist: (String) -> Unit,
    onClearPersonalization: () -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onClearImageCache: () -> Unit,
    onCheckUpdate: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var showClearConfirm by remember { mutableStateOf(false) }
    var showCrossfadeWarning by remember { mutableStateOf(false) }
    val dynamicColorSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val repository = BuildConfig.UPDATE_REPO
    val maintainerUrl = "https://github.com/${repository.substringBefore('/')}"
    val repositoryUrl = "https://github.com/$repository"
    val creditsUrl = "$repositoryUrl/blob/main/CREDITS.md"
    val licenseUrl = "$repositoryUrl/blob/main/LICENSE"
    val donationUrl = stringResource(R.string.settings_donation_url)
    val linkError = stringResource(R.string.error_open_link)
    val openLink: (String) -> Unit = { url -> openExternalLink(context, url, linkError) }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.content_back)
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                SettingsSectionLabel(stringResource(R.string.settings_section_playback))
                SettingsGroup {
                    SegmentRow(
                        icon = Icons.Default.SwapHoriz,
                        title = stringResource(R.string.settings_transition_title),
                        subtitle = stringResource(R.string.settings_transition_subtitle),
                        options = listOf(
                            SegmentOption(
                                label = stringResource(R.string.transition_gapless),
                                selected = state.transitionMode == TransitionMode.GAPLESS,
                                onClick = { onSelectTransition(TransitionMode.GAPLESS) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.transition_crossfade),
                                selected = state.transitionMode == TransitionMode.CROSSFADE,
                                onClick = {
                                    if (state.lowRamDevice &&
                                        state.transitionMode != TransitionMode.CROSSFADE
                                    ) {
                                        showCrossfadeWarning = true
                                    } else {
                                        onSelectTransition(TransitionMode.CROSSFADE)
                                    }
                                }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.transition_fade),
                                selected = state.transitionMode == TransitionMode.FADE,
                                onClick = { onSelectTransition(TransitionMode.FADE) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.transition_direct),
                                selected = state.transitionMode == TransitionMode.DIRECT,
                                onClick = { onSelectTransition(TransitionMode.DIRECT) }
                            )
                        ),
                        warning = if (state.lowRamDevice &&
                            state.transitionMode == TransitionMode.CROSSFADE
                        ) {
                            stringResource(R.string.crossfade_low_ram_active)
                        } else {
                            null
                        }
                    )
                    SegmentRow(
                        icon = Icons.Default.Equalizer,
                        title = stringResource(R.string.settings_audio_title),
                        subtitle = stringResource(R.string.settings_audio_subtitle),
                        options = listOf(
                            SegmentOption(
                                label = stringResource(R.string.quality_low_short),
                                selected = state.audioQuality == AudioQuality.LOW,
                                onClick = { onSelectQuality(AudioQuality.LOW) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.quality_normal_short),
                                selected = state.audioQuality == AudioQuality.NORMAL,
                                onClick = { onSelectQuality(AudioQuality.NORMAL) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.quality_high_short),
                                selected = state.audioQuality == AudioQuality.HIGH,
                                onClick = { onSelectQuality(AudioQuality.HIGH) }
                            )
                        )
                    )
                    SwitchRow(
                        icon = Icons.Default.Lyrics,
                        title = stringResource(R.string.settings_karaoke_title),
                        subtitle = if (state.liteMode) {
                            stringResource(R.string.settings_karaoke_lite_subtitle)
                        } else {
                            stringResource(R.string.settings_karaoke_subtitle)
                        },
                        checked = state.karaokeEnabled,
                        onCheckedChange = onToggleKaraoke
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_appearance))
                SettingsGroup {
                    SwitchRow(
                        icon = Icons.Default.Memory,
                        title = stringResource(R.string.settings_lite_title),
                        subtitle = stringResource(R.string.settings_lite_subtitle),
                        checked = state.liteMode,
                        onCheckedChange = onToggleLiteMode
                    )
                    SwitchRow(
                        icon = Icons.Default.Waves,
                        title = stringResource(R.string.settings_animations_title),
                        subtitle = if (state.liteMode) {
                            stringResource(R.string.settings_animations_lite_subtitle)
                        } else {
                            stringResource(R.string.settings_animations_subtitle)
                        },
                        checked = state.animationsEnabled,
                        onCheckedChange = onToggleAnimations
                    )
                    SwitchRow(
                        icon = Icons.Default.Palette,
                        title = stringResource(R.string.settings_dynamic_color_title),
                        subtitle = if (dynamicColorSupported) {
                            stringResource(R.string.settings_dynamic_color_subtitle)
                        } else {
                            stringResource(R.string.settings_dynamic_color_unavailable)
                        },
                        checked = dynamicColorSupported && state.dynamicColorEnabled,
                        enabled = dynamicColorSupported,
                        onCheckedChange = onToggleDynamicColor
                    )
                    SegmentRow(
                        icon = Icons.Default.Image,
                        title = stringResource(R.string.settings_cover_title),
                        subtitle = stringResource(R.string.settings_cover_subtitle),
                        options = listOf(
                            SegmentOption(
                                label = stringResource(R.string.cover_low),
                                selected = state.coverQuality == CoverQuality.LOW,
                                onClick = { onSelectCoverQuality(CoverQuality.LOW) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.cover_medium),
                                selected = state.coverQuality == CoverQuality.MEDIUM,
                                onClick = { onSelectCoverQuality(CoverQuality.MEDIUM) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.cover_high),
                                selected = state.coverQuality == CoverQuality.HIGH,
                                onClick = { onSelectCoverQuality(CoverQuality.HIGH) }
                            )
                        )
                    )
                    SegmentRow(
                        icon = Icons.Default.Language,
                        title = stringResource(R.string.settings_language_title),
                        subtitle = stringResource(R.string.settings_language_subtitle),
                        options = listOf(
                            SegmentOption(
                                label = stringResource(R.string.language_indonesian),
                                selected = state.appLanguage == AppLanguage.INDONESIAN,
                                onClick = { onSelectLanguage(AppLanguage.INDONESIAN) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.language_english),
                                selected = state.appLanguage == AppLanguage.ENGLISH,
                                onClick = { onSelectLanguage(AppLanguage.ENGLISH) }
                            )
                        )
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_storage))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
                ) {
                    val stackedAction = useStackedSettingActions()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIcon(Icons.Default.Storage)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_cache_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_cache_usage,
                                    formatBytes(imageCacheBytes),
                                    formatBytes(imageCacheMaxBytes)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!stackedAction) {
                            TextButton(
                                onClick = onClearImageCache,
                                enabled = imageCacheBytes > 0L
                            ) {
                                Text(stringResource(R.string.settings_cache_clear))
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (imageCacheMaxBytes > 0L) {
                                (imageCacheBytes.toFloat() / imageCacheMaxBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 52.dp, top = 8.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    if (stackedAction) {
                        TextButton(
                            onClick = onClearImageCache,
                            enabled = imageCacheBytes > 0L,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(stringResource(R.string.settings_cache_clear))
                        }
                    }
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_personalization))
                SettingsGroup {
                    SwitchRow(
                        icon = Icons.Default.AutoAwesome,
                        title = stringResource(R.string.settings_personal_title),
                        subtitle = stringResource(R.string.settings_personal_subtitle),
                        checked = state.personalizationEnabled,
                        onCheckedChange = onTogglePersonalization
                    )
                    SegmentRow(
                        icon = Icons.Default.Tune,
                        title = stringResource(R.string.settings_discovery_title),
                        subtitle = stringResource(R.string.settings_discovery_subtitle),
                        enabled = state.personalizationEnabled,
                        options = listOf(
                            SegmentOption(
                                label = stringResource(R.string.discovery_familiar),
                                selected = state.discoveryLevel == DiscoveryLevel.FAMILIAR,
                                enabled = state.personalizationEnabled,
                                onClick = { onSelectDiscovery(DiscoveryLevel.FAMILIAR) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.discovery_balanced),
                                selected = state.discoveryLevel == DiscoveryLevel.BALANCED,
                                enabled = state.personalizationEnabled,
                                onClick = { onSelectDiscovery(DiscoveryLevel.BALANCED) }
                            ),
                            SegmentOption(
                                label = stringResource(R.string.discovery_discover),
                                selected = state.discoveryLevel == DiscoveryLevel.DISCOVER,
                                enabled = state.personalizationEnabled,
                                onClick = { onSelectDiscovery(DiscoveryLevel.DISCOVER) }
                            )
                        )
                    )
                    ActionRow(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.settings_artists_title),
                        subtitle = if (state.favoriteArtists.isEmpty()) {
                            stringResource(R.string.settings_artists_empty)
                        } else {
                            stringResource(R.string.settings_artists_subtitle, state.favoriteArtists.size)
                        },
                        actionLabel = stringResource(R.string.settings_artists_action),
                        enabled = state.personalizationEnabled,
                        onClick = onOpenArtistPicker
                    )
                    ActionRow(
                        icon = Icons.Default.Category,
                        title = stringResource(R.string.settings_genres_title),
                        subtitle = if (state.favoriteGenres.isEmpty()) {
                            stringResource(R.string.settings_genres_empty)
                        } else {
                            stringResource(R.string.settings_genres_subtitle, state.favoriteGenres.size)
                        },
                        actionLabel = stringResource(R.string.settings_genres_action),
                        enabled = state.personalizationEnabled,
                        onClick = onOpenGenrePicker
                    )
                    HiddenArtistsBlock(
                        artists = hiddenArtists,
                        onRemove = onRemoveHiddenArtist
                    )
                    DestructiveRow(
                        icon = Icons.Default.DeleteOutline,
                        title = stringResource(R.string.settings_clear_personal),
                        subtitle = stringResource(R.string.settings_clear_personal_subtitle),
                        onClick = { showClearConfirm = true }
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_about))
                SettingsGroup {
                    if (BuildConfig.HAS_UPDATER) {
                        ActionRow(
                            icon = Icons.Default.SystemUpdate,
                            title = stringResource(R.string.settings_update_title),
                            subtitle = stringResource(R.string.settings_update_subtitle),
                            actionLabel = stringResource(R.string.settings_update_action),
                            enabled = true,
                            onClick = onCheckUpdate
                        )
                    }
                    ProfileRow(
                        icon = Icons.Default.PhoneAndroid,
                        title = stringResource(R.string.settings_device_title),
                        subtitle = deviceProfileSummary(deviceProfile)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InfoRow(
                        icon = Icons.Default.Cloud,
                        label = stringResource(R.string.settings_source_label),
                        value = stringResource(R.string.settings_source_value)
                    )
                    InfoRow(
                        icon = Icons.Default.Schedule,
                        label = stringResource(R.string.settings_buffer_label),
                        value = stringResource(R.string.settings_buffer_value)
                    )
                    InfoRow(
                        icon = Icons.Default.Info,
                        label = stringResource(R.string.settings_version_label),
                        value = stringResource(R.string.settings_version_value, BuildConfig.VERSION_NAME)
                    )
                }
                Spacer(Modifier.height(8.dp))
                SettingsGroup {
                    LinkRow(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.settings_maintainer_title),
                        subtitle = stringResource(
                            R.string.settings_maintainer_value,
                            repository.substringBefore('/')
                        ),
                        onClick = { openLink(maintainerUrl) }
                    )
                    LinkRow(
                        icon = Icons.Default.Code,
                        title = stringResource(R.string.settings_repo_title),
                        subtitle = stringResource(R.string.settings_repo_value, repository),
                        onClick = { openLink(repositoryUrl) }
                    )
                    LinkRow(
                        icon = Icons.Default.Favorite,
                        title = stringResource(R.string.settings_donation_title),
                        subtitle = stringResource(R.string.settings_donation_value),
                        onClick = { openLink(donationUrl) }
                    )
                    LinkRow(
                        icon = Icons.Default.Description,
                        title = stringResource(R.string.settings_credits_title),
                        subtitle = stringResource(R.string.settings_credits_value),
                        onClick = { openLink(creditsUrl) }
                    )
                    LinkRow(
                        icon = Icons.Default.Policy,
                        title = stringResource(R.string.settings_license_title),
                        subtitle = stringResource(R.string.settings_license_value),
                        onClick = { openLink(licenseUrl) }
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }

        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text(stringResource(R.string.settings_clear_personal_confirm_title)) },
                text = { Text(stringResource(R.string.settings_clear_personal_confirm_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showClearConfirm = false
                            onClearPersonalization()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.settings_clear_personal_confirm),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text(stringResource(R.string.dialog_cancel))
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (showCrossfadeWarning) {
            AlertDialog(
                onDismissRequest = { showCrossfadeWarning = false },
                title = { Text(stringResource(R.string.crossfade_warning_title)) },
                text = { Text(stringResource(R.string.crossfade_warning_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showCrossfadeWarning = false
                            onSelectTransition(TransitionMode.CROSSFADE)
                        }
                    ) {
                        Text(stringResource(R.string.crossfade_warning_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCrossfadeWarning = false }) {
                        Text(stringResource(R.string.dialog_cancel))
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp)),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIcon(icon, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedBorderColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = Color.Transparent,
                uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

private class SegmentOption(
    val label: String,
    val selected: Boolean,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@Composable
private fun SegmentRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    options: List<SegmentOption>,
    enabled: Boolean = true,
    warning: String? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsIcon(icon, enabled = enabled)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (segmentsFillRow(options)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                options.forEach { option ->
                    OptionPill(
                        label = option.label,
                        selected = option.selected,
                        enabled = enabled && option.enabled,
                        onClick = option.onClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                options.forEach { option ->
                    OptionPill(
                        label = option.label,
                        selected = option.selected,
                        enabled = enabled && option.enabled,
                        onClick = option.onClick
                    )
                }
            }
        }
        if (warning != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = warning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/**
 * Option pills share the row when every label still fits on one line, so the
 * card does not leave a dead area beside a short left-aligned group without
 * wrapping a label inside a stretched pill. The label is measured with the
 * same style and font scale the pill draws, so a larger font simply falls back
 * to the wrapping flow instead of guessing from the screen width.
 */
@Composable
private fun segmentsFillRow(options: List<SegmentOption>): Boolean {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    val widestLabelDp = options.maxOf { option ->
        with(density) {
            measurer.measure(text = option.label, style = style).size.width.toDp().value
        }
    }
    val cardWidthDp = LocalConfiguration.current.screenWidthDp - 72f
    val segmentWidthDp = (cardWidthDp - 6f * (options.size - 1)) / options.size
    return segmentWidthDp >= widestLabelDp + 25f
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val stackedAction = useStackedSettingActions()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIcon(icon, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (stackedAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 6.dp)
                )
            }
        }
        if (!stackedAction) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DestructiveRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProfileRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun HiddenArtistsBlock(
    artists: List<String>,
    onRemove: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingsIcon(Icons.Default.PersonOff)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_hidden_title),
                    style = MaterialTheme.typography.titleSmall
                )
                if (artists.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_hidden_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (artists.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(start = 52.dp)
            ) {
                items(items = artists, key = { it.lowercase() }) { artist ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onRemove(artist) }
                            .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(artist, style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.content_delete),
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsIcon(icon: ImageVector, enabled: Boolean = true) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        color = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            selected -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier
            .clip(RoundedCornerShape(if (selected) 20.dp else 12.dp))
            .background(
                when {
                    !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp)
    )
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Spacer(Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}

/**
 * At 320 dp with the largest font there is no room for a row's copy and its
 * action side by side; the action drops below the copy instead of squeezing
 * the title into a broken wrap. Splitting the same width rule keeps the
 * Settings list consistent over a font or display size change.
 */
@Composable
private fun useStackedSettingActions(): Boolean {
    val widthDp = LocalConfiguration.current.screenWidthDp
    val fontScale = LocalDensity.current.fontScale
    return widthDp < 340 || fontScale > 1.15f
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun openExternalLink(context: Context, url: String, failureMessage: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure {
            Log.w("Zyn", "No app can open $url", it)
            Toast.makeText(context, failureMessage, Toast.LENGTH_SHORT).show()
        }
}
