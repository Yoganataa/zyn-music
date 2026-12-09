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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import me.yoganata.zyn.ui.components.BrandLogo
import me.yoganata.zyn.ui.components.deviceTierLabel
import java.util.Locale

/**
 * Full Settings screen: quick toggles first, then Playback, Display, Storage,
 * Personalization, About, and Links. Every switch, row, and dialog writes a
 * preference the UI and playback actually use. Choice rows show the active
 * value and open a small dialog instead of stretching four pills under the
 * title; at 320 dp with the largest font the value moves under the subtitle so
 * no label is squeezed.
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
    var showTransitionDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showCoverDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showHiddenArtistsDialog by remember { mutableStateOf(false) }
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

    val transitionLabel = when (state.transitionMode) {
        TransitionMode.GAPLESS -> stringResource(R.string.transition_gapless)
        TransitionMode.CROSSFADE -> stringResource(R.string.transition_crossfade)
        TransitionMode.FADE -> stringResource(R.string.transition_fade)
        TransitionMode.DIRECT -> stringResource(R.string.transition_direct)
    }
    val qualityLabel = when (state.audioQuality) {
        AudioQuality.LOW -> stringResource(R.string.quality_low_short)
        AudioQuality.NORMAL -> stringResource(R.string.quality_normal_short)
        AudioQuality.HIGH -> stringResource(R.string.quality_high_short)
    }
    val coverLabel = when (state.coverQuality) {
        CoverQuality.LOW -> stringResource(R.string.cover_low)
        CoverQuality.MEDIUM -> stringResource(R.string.cover_medium)
        CoverQuality.HIGH -> stringResource(R.string.cover_high)
    }
    val languageLabel = when (state.appLanguage) {
        AppLanguage.INDONESIAN -> stringResource(R.string.language_indonesian)
        AppLanguage.ENGLISH -> stringResource(R.string.language_english)
    }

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
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.content_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 1
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                SettingsSectionLabel(stringResource(R.string.settings_section_quick))
                QuickSettingsGrid(
                    items = listOf(
                        QuickSetting(
                            icon = Icons.Default.Memory,
                            title = stringResource(R.string.settings_lite_title),
                            subtitle = stringResource(R.string.settings_lite_subtitle),
                            checked = state.liteMode,
                            onCheckedChange = onToggleLiteMode
                        ),
                        QuickSetting(
                            icon = Icons.Default.Waves,
                            title = stringResource(R.string.settings_animations_title),
                            subtitle = if (state.liteMode) {
                                stringResource(R.string.settings_animations_lite_subtitle)
                            } else {
                                stringResource(R.string.settings_animations_subtitle)
                            },
                            checked = state.animationsEnabled,
                            onCheckedChange = onToggleAnimations
                        ),
                        QuickSetting(
                            icon = Icons.Default.Lyrics,
                            title = stringResource(R.string.settings_karaoke_title),
                            subtitle = if (state.liteMode) {
                                stringResource(R.string.settings_karaoke_lite_subtitle)
                            } else {
                                stringResource(R.string.settings_karaoke_subtitle)
                            },
                            checked = state.karaokeEnabled,
                            onCheckedChange = onToggleKaraoke
                        ),
                        QuickSetting(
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
                    )
                )

                SettingsSectionLabel(stringResource(R.string.settings_section_playback))
                SettingsGroup {
                    ChoiceRow(
                        icon = Icons.Default.SwapHoriz,
                        title = stringResource(R.string.settings_transition_title),
                        subtitle = stringResource(R.string.settings_transition_subtitle),
                        value = transitionLabel,
                        warning = if (state.lowRamDevice &&
                            state.transitionMode == TransitionMode.CROSSFADE
                        ) {
                            stringResource(R.string.crossfade_low_ram_active)
                        } else {
                            null
                        },
                        onClick = { showTransitionDialog = true }
                    )
                    ChoiceRow(
                        icon = Icons.Default.Equalizer,
                        title = stringResource(R.string.settings_audio_title),
                        subtitle = stringResource(R.string.settings_audio_subtitle),
                        value = qualityLabel,
                        onClick = { showQualityDialog = true }
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_display))
                SettingsGroup {
                    ChoiceRow(
                        icon = Icons.Default.Image,
                        title = stringResource(R.string.settings_cover_title),
                        subtitle = stringResource(R.string.settings_cover_subtitle),
                        value = coverLabel,
                        onClick = { showCoverDialog = true }
                    )
                    ChoiceRow(
                        icon = Icons.Default.Language,
                        title = stringResource(R.string.settings_language_title),
                        subtitle = stringResource(R.string.settings_language_subtitle),
                        value = languageLabel,
                        onClick = { showLanguageDialog = true }
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_storage))
                StorageCard(
                    imageCacheBytes = imageCacheBytes,
                    imageCacheMaxBytes = imageCacheMaxBytes,
                    onClear = onClearImageCache
                )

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
                    ChoiceRow(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.settings_artists_title),
                        value = selectionValue(state.favoriteArtists.size),
                        enabled = state.personalizationEnabled,
                        onClick = onOpenArtistPicker
                    )
                    ChoiceRow(
                        icon = Icons.Default.Category,
                        title = stringResource(R.string.settings_genres_title),
                        value = selectionValue(state.favoriteGenres.size),
                        enabled = state.personalizationEnabled,
                        onClick = onOpenGenrePicker
                    )
                    ChoiceRow(
                        icon = Icons.Default.PersonOff,
                        title = stringResource(R.string.settings_hidden_title),
                        value = selectionValue(hiddenArtists.size),
                        onClick = { showHiddenArtistsDialog = true }
                    )
                    DestructiveRow(
                        title = stringResource(R.string.settings_clear_personal),
                        subtitle = stringResource(R.string.settings_clear_personal_subtitle),
                        onClick = { showClearConfirm = true }
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_about))
                AboutCard(
                    deviceProfile = deviceProfile,
                    onCheckUpdate = onCheckUpdate
                )

                SettingsSectionLabel(stringResource(R.string.settings_section_links))
                SettingsGroup {
                    LinkRow(
                        title = stringResource(R.string.settings_maintainer_title),
                        value = stringResource(
                            R.string.settings_maintainer_value,
                            repository.substringBefore('/')
                        ),
                        onClick = { openLink(maintainerUrl) }
                    )
                    LinkRow(
                        title = stringResource(R.string.settings_repo_title),
                        value = repository.substringAfterLast('/'),
                        onClick = { openLink(repositoryUrl) }
                    )
                    LinkRow(
                        title = stringResource(R.string.settings_donation_title),
                        value = stringResource(R.string.settings_donation_value),
                        onClick = { openLink(donationUrl) }
                    )
                    LinkRow(
                        title = stringResource(R.string.settings_credits_title),
                        value = stringResource(R.string.settings_credits_value),
                        onClick = { openLink(creditsUrl) }
                    )
                    LinkRow(
                        title = stringResource(R.string.settings_license_title),
                        value = stringResource(R.string.settings_license_value),
                        onClick = { openLink(licenseUrl) }
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }

        if (showTransitionDialog) {
            ChoiceDialog(
                title = stringResource(R.string.settings_transition_title),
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
                onDismiss = { showTransitionDialog = false }
            )
        }

        if (showQualityDialog) {
            ChoiceDialog(
                title = stringResource(R.string.settings_audio_title),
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
                ),
                onDismiss = { showQualityDialog = false }
            )
        }

        if (showCoverDialog) {
            ChoiceDialog(
                title = stringResource(R.string.settings_cover_title),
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
                ),
                onDismiss = { showCoverDialog = false }
            )
        }

        if (showLanguageDialog) {
            ChoiceDialog(
                title = stringResource(R.string.settings_language_title),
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
                ),
                onDismiss = { showLanguageDialog = false }
            )
        }

        if (showHiddenArtistsDialog) {
            HiddenArtistsDialog(
                artists = hiddenArtists,
                onRemove = onRemoveHiddenArtist,
                onDismiss = { showHiddenArtistsDialog = false }
            )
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

private data class QuickSetting(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val checked: Boolean,
    val enabled: Boolean = true,
    val onCheckedChange: (Boolean) -> Unit
)

@Composable
private fun QuickSettingsGrid(items: List<QuickSetting>) {
    // Two columns are the design's default; at 320 dp with the largest font a
    // card would have ~106 dp of text width, so the grid turns into full-width
    // tiles instead of wrapping every title and subtitle into a narrow column.
    if (useStackedSettingActions()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item -> QuickSettingRow(item) }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { item ->
                        QuickSettingCard(
                            item = item,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSettingCard(item: QuickSetting, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .toggleable(
                value = item.checked,
                enabled = item.enabled,
                role = Role.Switch,
                onValueChange = item.onCheckedChange
            )
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = if (item.enabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.weight(1f))
            SettingsSwitch(
                checked = item.checked,
                enabled = item.enabled
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (item.enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickSettingRow(item: QuickSetting) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .toggleable(
                value = item.checked,
                enabled = item.enabled,
                role = Role.Switch,
                onValueChange = item.onCheckedChange
            )
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIcon(item.icon, enabled = item.enabled)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (item.enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SettingsSwitch(
            checked = item.checked,
            enabled = item.enabled,
            onCheckedChange = item.onCheckedChange
        )
    }
}

@Composable
private fun SettingsSwitch(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: ((Boolean) -> Unit)? = null
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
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
        SettingsSwitch(
            checked = checked,
            enabled = enabled
        )
    }
}

@Composable
private fun ChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String,
    enabled: Boolean = true,
    warning: String? = null,
    onClick: () -> Unit
) {
    val stacked = useStackedSettingActions()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIcon(icon, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (stacked) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (warning != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        if (!stacked) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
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
private fun StorageCard(
    imageCacheBytes: Long,
    imageCacheMaxBytes: Long,
    onClear: () -> Unit
) {
    val stacked = useStackedSettingActions()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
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
            if (!stacked) {
                ClearButton(
                    enabled = imageCacheBytes > 0L,
                    onClick = onClear
                )
            }
        }
        Spacer(Modifier.height(14.dp))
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
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        if (stacked) {
            Spacer(Modifier.height(8.dp))
            ClearButton(
                enabled = imageCacheBytes > 0L,
                onClick = onClear,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

@Composable
private fun ClearButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The pill stays visually small, but the touch target keeps Material's
    // 48 dp minimum so the cache can still be cleared easily at a large font.
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.settings_cache_clear),
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (enabled) MaterialTheme.colorScheme.surfaceVariant
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun AboutCard(
    deviceProfile: DeviceProfile,
    onCheckUpdate: () -> Unit
) {
    // The three fact columns need ~109 dp each; at 320 dp or a larger font the
    // labels above their values read better than a squeezed three-column row.
    val stacked = LocalConfiguration.current.screenWidthDp < 380 ||
        LocalDensity.current.fontScale > 1.15f
    val ramGb = (deviceProfile.totalRamBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandLogo(size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(
                        R.string.settings_about_version,
                        BuildConfig.VERSION_NAME
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AboutChip(stringResource(R.string.settings_about_ads))
                    AboutChip(stringResource(R.string.settings_about_login))
                }
            }
            if (!stacked && BuildConfig.HAS_UPDATER) {
                Spacer(Modifier.width(8.dp))
                UpdateButton(onCheckUpdate)
            }
        }
        if (stacked && BuildConfig.HAS_UPDATER) {
            Spacer(Modifier.height(12.dp))
            UpdateButton(onCheckUpdate, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )
        Spacer(Modifier.height(14.dp))
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AboutFact(
                    label = stringResource(R.string.settings_about_source),
                    value = stringResource(R.string.settings_source_short)
                )
                AboutFact(
                    label = stringResource(R.string.settings_about_buffer_label),
                    value = stringResource(R.string.settings_buffer_value)
                )
                AboutFact(
                    label = stringResource(
                        R.string.settings_about_device_label,
                        deviceTierLabel(deviceProfile.tier)
                    ),
                    value = stringResource(
                        R.string.settings_about_device_value,
                        ramGb,
                        deviceProfile.cores
                    )
                )
            }
        } else {
            Row {
                AboutFact(
                    label = stringResource(R.string.settings_about_source),
                    value = stringResource(R.string.settings_source_short),
                    modifier = Modifier.weight(1f)
                )
                AboutFact(
                    label = stringResource(R.string.settings_about_buffer_label),
                    value = stringResource(R.string.settings_buffer_value),
                    modifier = Modifier.weight(1f)
                )
                AboutFact(
                    label = stringResource(
                        R.string.settings_about_device_label,
                        deviceTierLabel(deviceProfile.tier)
                    ),
                    value = stringResource(
                        R.string.settings_about_device_value,
                        ramGb,
                        deviceProfile.cores
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AboutChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun UpdateButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 40.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
    ) {
        Icon(
            imageVector = Icons.Default.SystemUpdate,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.settings_update_action_short))
    }
}

@Composable
private fun AboutFact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(end = 8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall
        )
    }
}

@Composable
private fun LinkRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    val stacked = useStackedSettingActions()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (stacked) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!stacked) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun HiddenArtistsDialog(
    artists: List<String>,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_hidden_title)) },
        text = {
            if (artists.isEmpty()) {
                Text(stringResource(R.string.settings_hidden_empty))
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    artists.forEach { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onRemove(artist) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.content_delete),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_close))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun DestructiveRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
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
private fun ChoiceDialog(
    title: String,
    options: List<SegmentOption>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = option.enabled) {
                                option.onClick()
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = option.selected,
                            onClick = null,
                            enabled = option.enabled
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun selectionValue(count: Int): String {
    return if (count == 0) {
        stringResource(R.string.settings_value_none)
    } else {
        stringResource(R.string.settings_value_selected, count)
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
