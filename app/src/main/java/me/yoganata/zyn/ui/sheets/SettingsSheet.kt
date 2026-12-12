package me.yoganata.zyn.ui.sheets

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Explicit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.AppLanguage
import me.yoganata.zyn.data.local.ArtistPageLayout
import me.yoganata.zyn.data.local.AudioQuality
import me.yoganata.zyn.data.local.CoverQuality
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.local.PlayerLayout
import me.yoganata.zyn.data.local.TransitionMode
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.ExplicitFilter
import me.yoganata.zyn.ui.PlayerUiState
import me.yoganata.zyn.ui.components.BrandLogo
import me.yoganata.zyn.ui.components.deviceTierLabel
import me.yoganata.zyn.util.Formatters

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
    onToggleSkipSilence: (Boolean) -> Unit,
    onSelectExplicitFilter: (ExplicitFilter) -> Unit,
    lyricsAiBaseUrl: String,
    lyricsAiModel: String,
    lyricsAiApiKey: String,
    lyricsTranslationLanguage: String,
    onSaveLyricsAiSettings: (baseUrl: String, model: String, apiKey: String, language: String) -> Unit,
    localLibraryGranted: Boolean,
    onRequestLocalLibrary: () -> Unit,
    autoDownloadOnLike: Boolean,
    autoDownloadSavedCollections: Boolean,
    onToggleAutoDownloadOnLike: (Boolean) -> Unit,
    onToggleAutoDownloadSavedCollections: (Boolean) -> Unit,
    blockAiArtists: Boolean,
    onToggleBlockAiArtists: (Boolean) -> Unit,
    onSelectCoverQuality: (CoverQuality) -> Unit,
    onSelectPlayerLayout: (PlayerLayout) -> Unit,
    onSelectArtistPageLayout: (ArtistPageLayout) -> Unit,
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
    onOpenRecap: () -> Unit,
    onBackupLibrary: (Uri) -> Unit,
    onRestoreLibrary: (Uri) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var showClearConfirm by remember { mutableStateOf(false) }
    var showCrossfadeWarning by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<SettingsSheetTarget?>(null) }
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
    val backupDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val backupFileName = stringResource(R.string.backup_file_name, backupDate)
    val exportBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onBackupLibrary(uri) }
    val restoreBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onRestoreLibrary(uri) }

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
    val playerLayoutLabel = when (state.playerLayout) {
        PlayerLayout.FULL_BLEED -> stringResource(R.string.player_layout_full_bleed)
        PlayerLayout.CARD -> stringResource(R.string.player_layout_card)
    }
    val artistLayoutLabel = when (state.artistPageLayout) {
        ArtistPageLayout.BANNER -> stringResource(R.string.artist_layout_banner)
        ArtistPageLayout.COMPACT -> stringResource(R.string.artist_layout_compact)
    }
    val languageLabel = when (state.appLanguage) {
        AppLanguage.INDONESIAN -> stringResource(R.string.language_indonesian)
        AppLanguage.ENGLISH -> stringResource(R.string.language_english)
    }
    val discoveryLabel = when (state.discoveryLevel) {
        DiscoveryLevel.FAMILIAR -> stringResource(R.string.discovery_familiar)
        DiscoveryLevel.BALANCED -> stringResource(R.string.discovery_balanced)
        DiscoveryLevel.DISCOVER -> stringResource(R.string.discovery_discover)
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
                        onClick = { activeSheet = SettingsSheetTarget.TRANSITION }
                    )
                    ChoiceRow(
                        icon = Icons.Default.Equalizer,
                        title = stringResource(R.string.settings_audio_title),
                        subtitle = stringResource(R.string.settings_audio_subtitle),
                        value = qualityLabel,
                        onClick = { activeSheet = SettingsSheetTarget.AUDIO }
                    )
                    SwitchRow(
                        icon = Icons.Default.VolumeOff,
                        title = stringResource(R.string.settings_skip_silence_title),
                        subtitle = stringResource(R.string.settings_skip_silence_subtitle),
                        checked = state.skipSilenceEnabled,
                        onCheckedChange = onToggleSkipSilence
                    )
                    ChoiceRow(
                        icon = Icons.Default.Explicit,
                        title = stringResource(R.string.settings_explicit_title),
                        subtitle = stringResource(R.string.settings_explicit_subtitle),
                        value = explicitFilterLabel(state.explicitFilter),
                        onClick = { activeSheet = SettingsSheetTarget.EXPLICIT }
                    )
                    SwitchRow(
                        icon = Icons.Default.Block,
                        title = stringResource(R.string.settings_block_ai_title),
                        subtitle = stringResource(R.string.settings_block_ai_subtitle),
                        checked = blockAiArtists,
                        onCheckedChange = onToggleBlockAiArtists
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_lyrics))
                SettingsGroup {
                    ChoiceRow(
                        icon = Icons.Default.Translate,
                        title = stringResource(R.string.lyrics_translate_title),
                        subtitle = stringResource(R.string.lyrics_translate_subtitle),
                        value = if (lyricsAiApiKey.isNotBlank()) {
                            stringResource(R.string.settings_value_configured)
                        } else {
                            stringResource(R.string.settings_value_none)
                        },
                        onClick = { activeSheet = SettingsSheetTarget.LYRICS_AI }
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_library))
                SettingsGroup {
                    ChoiceRow(
                        icon = Icons.Default.LibraryMusic,
                        title = stringResource(R.string.local_library_title),
                        subtitle = stringResource(R.string.local_library_subtitle),
                        value = if (localLibraryGranted) {
                            stringResource(R.string.settings_value_configured)
                        } else {
                            stringResource(R.string.settings_value_none)
                        },
                        onClick = onRequestLocalLibrary
                    )
                    SwitchRow(
                        icon = Icons.Default.DownloadDone,
                        title = stringResource(R.string.settings_auto_download_like_title),
                        subtitle = stringResource(R.string.settings_auto_download_like_subtitle),
                        checked = autoDownloadOnLike,
                        onCheckedChange = onToggleAutoDownloadOnLike
                    )
                    SwitchRow(
                        icon = Icons.Default.LibraryAdd,
                        title = stringResource(R.string.settings_auto_download_saved_title),
                        subtitle = stringResource(R.string.settings_auto_download_saved_subtitle),
                        checked = autoDownloadSavedCollections,
                        onCheckedChange = onToggleAutoDownloadSavedCollections
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_display))
                SettingsGroup {
                    ChoiceRow(
                        icon = Icons.Default.AspectRatio,
                        title = stringResource(R.string.settings_player_layout_title),
                        subtitle = stringResource(R.string.settings_player_layout_subtitle),
                        value = playerLayoutLabel,
                        onClick = { activeSheet = SettingsSheetTarget.PLAYER_LAYOUT }
                    )
                    ChoiceRow(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.settings_artist_layout_title),
                        subtitle = stringResource(R.string.settings_artist_layout_subtitle),
                        value = artistLayoutLabel,
                        onClick = { activeSheet = SettingsSheetTarget.ARTIST_LAYOUT }
                    )
                    ChoiceRow(
                        icon = Icons.Default.Image,
                        title = stringResource(R.string.settings_cover_title),
                        subtitle = stringResource(R.string.settings_cover_subtitle),
                        value = coverLabel,
                        onClick = { activeSheet = SettingsSheetTarget.COVER }
                    )
                    ChoiceRow(
                        icon = Icons.Default.Language,
                        title = stringResource(R.string.settings_language_title),
                        subtitle = stringResource(R.string.settings_language_subtitle),
                        value = languageLabel,
                        onClick = { activeSheet = SettingsSheetTarget.LANGUAGE }
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_storage))
                StorageCard(
                    imageCacheBytes = imageCacheBytes,
                    imageCacheMaxBytes = imageCacheMaxBytes,
                    onClear = onClearImageCache
                )

                SettingsSectionLabel(stringResource(R.string.settings_section_backup))
                SettingsGroup {
                    ChoiceRow(
                        icon = Icons.Default.Backup,
                        title = stringResource(R.string.backup_export_title),
                        subtitle = stringResource(R.string.backup_export_subtitle),
                        onClick = { exportBackup.launch(backupFileName) }
                    )
                    ChoiceRow(
                        icon = Icons.Default.Restore,
                        title = stringResource(R.string.backup_restore_title),
                        subtitle = stringResource(R.string.backup_restore_subtitle),
                        onClick = { restoreBackup.launch(arrayOf("*/*")) }
                    )
                }

                SettingsSectionLabel(stringResource(R.string.settings_section_personalization))
                SettingsGroup {
                    ChoiceRow(
                        icon = Icons.Default.Insights,
                        title = stringResource(R.string.settings_recap_title),
                        subtitle = stringResource(R.string.settings_recap_subtitle),
                        onClick = onOpenRecap
                    )
                    SwitchRow(
                        icon = Icons.Default.AutoAwesome,
                        title = stringResource(R.string.settings_personal_title),
                        subtitle = stringResource(R.string.settings_personal_subtitle),
                        checked = state.personalizationEnabled,
                        onCheckedChange = onTogglePersonalization
                    )
                    ChoiceRow(
                        icon = Icons.Default.Tune,
                        title = stringResource(R.string.settings_discovery_title),
                        subtitle = stringResource(R.string.settings_discovery_subtitle),
                        value = discoveryLabel,
                        enabled = state.personalizationEnabled,
                        onClick = { activeSheet = SettingsSheetTarget.DISCOVERY }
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
                        onClick = { activeSheet = SettingsSheetTarget.HIDDEN_ARTISTS }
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

        when (activeSheet) {
            SettingsSheetTarget.TRANSITION -> ChoiceSheet(
                title = stringResource(R.string.settings_transition_title),
                options = listOf(
                    ChoiceSheetOption(stringResource(R.string.transition_gapless)),
                    ChoiceSheetOption(stringResource(R.string.transition_crossfade)),
                    ChoiceSheetOption(stringResource(R.string.transition_fade)),
                    ChoiceSheetOption(stringResource(R.string.transition_direct))
                ),
                selectedIndex = state.transitionMode.ordinal,
                onSelect = { index ->
                    val mode = TransitionMode.entries[index]
                    if (mode == TransitionMode.CROSSFADE &&
                        state.lowRamDevice &&
                        state.transitionMode != TransitionMode.CROSSFADE
                    ) {
                        showCrossfadeWarning = true
                    } else {
                        onSelectTransition(mode)
                    }
                },
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.AUDIO -> ChoiceSheet(
                title = stringResource(R.string.settings_audio_title),
                options = listOf(
                    ChoiceSheetOption(stringResource(R.string.quality_low_short)),
                    ChoiceSheetOption(stringResource(R.string.quality_normal_short)),
                    ChoiceSheetOption(stringResource(R.string.quality_high_short))
                ),
                selectedIndex = state.audioQuality.ordinal,
                onSelect = { index -> onSelectQuality(AudioQuality.entries[index]) },
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.COVER -> ChoiceSheet(
                title = stringResource(R.string.settings_cover_title),
                options = listOf(
                    ChoiceSheetOption(stringResource(R.string.cover_low)),
                    ChoiceSheetOption(stringResource(R.string.cover_medium)),
                    ChoiceSheetOption(stringResource(R.string.cover_high))
                ),
                selectedIndex = state.coverQuality.ordinal,
                onSelect = { index -> onSelectCoverQuality(CoverQuality.entries[index]) },
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.PLAYER_LAYOUT -> ChoiceSheet(
                title = stringResource(R.string.settings_player_layout_title),
                options = listOf(
                    ChoiceSheetOption(stringResource(R.string.player_layout_full_bleed)),
                    ChoiceSheetOption(stringResource(R.string.player_layout_card))
                ),
                selectedIndex = state.playerLayout.ordinal,
                onSelect = { index -> onSelectPlayerLayout(PlayerLayout.entries[index]) },
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.ARTIST_LAYOUT -> ChoiceSheet(
                title = stringResource(R.string.settings_artist_layout_title),
                options = listOf(
                    ChoiceSheetOption(stringResource(R.string.artist_layout_banner)),
                    ChoiceSheetOption(stringResource(R.string.artist_layout_compact))
                ),
                selectedIndex = state.artistPageLayout.ordinal,
                onSelect = { index -> onSelectArtistPageLayout(ArtistPageLayout.entries[index]) },
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.LANGUAGE -> ChoiceSheet(
                title = stringResource(R.string.settings_language_title),
                options = listOf(
                    ChoiceSheetOption(stringResource(R.string.language_indonesian)),
                    ChoiceSheetOption(stringResource(R.string.language_english))
                ),
                selectedIndex = state.appLanguage.ordinal,
                onSelect = { index -> onSelectLanguage(AppLanguage.entries[index]) },
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.DISCOVERY -> DiscoverySheet(
                description = stringResource(discoveryDescription(state.discoveryLevel)),
                selectedIndex = state.discoveryLevel.ordinal,
                onSelect = { index -> onSelectDiscovery(DiscoveryLevel.entries[index]) },
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.HIDDEN_ARTISTS -> HiddenArtistsSheet(
                artists = hiddenArtists,
                onRemove = onRemoveHiddenArtist,
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.EXPLICIT -> ExplicitFilterSheet(
                selected = state.explicitFilter,
                onSelect = { filter ->
                    onSelectExplicitFilter(filter)
                    activeSheet = null
                },
                onDismiss = { activeSheet = null }
            )

            SettingsSheetTarget.LYRICS_AI -> LyricsAiSettingsSheet(
                baseUrl = lyricsAiBaseUrl,
                model = lyricsAiModel,
                apiKey = lyricsAiApiKey,
                language = lyricsTranslationLanguage,
                onSave = { base, model, key, language ->
                    onSaveLyricsAiSettings(base, model, key, language)
                    activeSheet = null
                },
                onDismiss = { activeSheet = null }
            )

            null -> Unit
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
    value: String = "",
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
            if (stacked && value.isNotEmpty()) {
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
        if (!stacked && value.isNotEmpty()) {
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
                        Formatters.fileSize(imageCacheBytes),
                        Formatters.fileSize(imageCacheMaxBytes)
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
        if (!stacked && value.isNotEmpty()) {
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
private fun explicitFilterLabel(filter: ExplicitFilter): String = stringResource(
    when (filter) {
        ExplicitFilter.ALL -> R.string.explicit_all
        ExplicitFilter.HIDE_EXPLICIT -> R.string.explicit_hide
        ExplicitFilter.EXPLICIT_ONLY -> R.string.explicit_only
    }
)

@Composable
private fun ExplicitFilterSheet(
    selected: ExplicitFilter,
    onSelect: (ExplicitFilter) -> Unit,
    onDismiss: () -> Unit
) {
    ChoiceSheet(
        title = stringResource(R.string.settings_explicit_title),
        subtitle = stringResource(R.string.settings_explicit_subtitle),
        options = listOf(
            ChoiceSheetOption(
                label = stringResource(R.string.explicit_all),
                description = stringResource(R.string.explicit_all_desc)
            ),
            ChoiceSheetOption(
                label = stringResource(R.string.explicit_hide),
                description = stringResource(R.string.explicit_hide_desc)
            ),
            ChoiceSheetOption(
                label = stringResource(R.string.explicit_only),
                description = stringResource(R.string.explicit_only_desc)
            )
        ),
        selectedIndex = selected.ordinal,
        onSelect = { index -> onSelect(ExplicitFilter.entries[index]) },
        onDismiss = onDismiss
    )
}

@Composable
private fun LyricsAiSettingsSheet(
    baseUrl: String,
    model: String,
    apiKey: String,
    language: String,
    onSave: (baseUrl: String, model: String, apiKey: String, language: String) -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember(baseUrl) { mutableStateOf(baseUrl) }
    var modelValue by remember(model) { mutableStateOf(model) }
    var keyValue by remember(apiKey) { mutableStateOf(apiKey) }
    var languageValue by remember(language) { mutableStateOf(language) }
    AppBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            title = stringResource(R.string.lyrics_translate_title),
            subtitle = stringResource(R.string.lyrics_translate_sheet_subtitle)
        )
        Spacer(Modifier.height(12.dp))
        androidx.compose.material3.OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text(stringResource(R.string.lyrics_ai_base_url_label)) },
            placeholder = { Text(stringResource(R.string.lyrics_ai_base_url_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.OutlinedTextField(
            value = modelValue,
            onValueChange = { modelValue = it },
            label = { Text(stringResource(R.string.lyrics_ai_model_label)) },
            placeholder = { Text(stringResource(R.string.lyrics_ai_model_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.OutlinedTextField(
            value = keyValue,
            onValueChange = { keyValue = it },
            label = { Text(stringResource(R.string.lyrics_ai_key_label)) },
            placeholder = { Text(stringResource(R.string.lyrics_ai_key_hint)) },
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.OutlinedTextField(
            value = languageValue,
            onValueChange = { languageValue = it },
            label = { Text(stringResource(R.string.lyrics_ai_language_label)) },
            placeholder = { Text(stringResource(R.string.lyrics_ai_language_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
            TextButton(
                onClick = {
                    onSave(url.trim(), modelValue.trim(), keyValue.trim(), languageValue.trim())
                }
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        }
    }
}

private fun discoveryDescription(level: DiscoveryLevel): Int = when (level) {
    DiscoveryLevel.FAMILIAR -> R.string.discovery_familiar_desc
    DiscoveryLevel.BALANCED -> R.string.discovery_balanced_desc
    DiscoveryLevel.DISCOVER -> R.string.discovery_discover_desc
}

@Composable
private fun selectionValue(count: Int): String {
    return if (count == 0) {
        stringResource(R.string.settings_value_none)
    } else {
        stringResource(R.string.settings_value_selected, count)
    }
}

private enum class SettingsSheetTarget {
    TRANSITION,
    AUDIO,
    COVER,
    PLAYER_LAYOUT,
    ARTIST_LAYOUT,
    LANGUAGE,
    DISCOVERY,
    HIDDEN_ARTISTS,
    EXPLICIT,
    LYRICS_AI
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

private fun openExternalLink(context: Context, url: String, failureMessage: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure {
            Log.w("Zyn", "No app can open $url", it)
            Toast.makeText(context, failureMessage, Toast.LENGTH_SHORT).show()
        }
}
