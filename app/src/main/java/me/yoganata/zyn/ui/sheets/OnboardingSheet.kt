package me.yoganata.zyn.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.CoverQuality
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.GenreCatalog
import me.yoganata.zyn.ui.components.FilterPill
import me.yoganata.zyn.ui.components.deviceTierLabel
import me.yoganata.zyn.ui.theme.LocalMotion

private const val STEP_DEVICE = 0
private const val STEP_GENRES = 1
private const val STEP_ARTISTS = 2
private const val STEP_COUNT = 3

/**
 * First-run setup. The device check is informational and cannot be skipped:
 * it explains the preset Zyn applied. Genre/discovery and artists are optional
 * and can be left empty without blocking playback.
 */
@Composable
fun OnboardingSheet(
    deviceProfile: DeviceProfile,
    initialArtists: List<String>,
    initialGenres: List<String>,
    initialDiscovery: DiscoveryLevel,
    suggestions: List<ArtistSuggestion>,
    genreSuggestions: List<ArtistSuggestion>,
    isLoadingGenreSuggestions: Boolean,
    isLoadingMoreArtists: Boolean,
    canLoadMoreArtists: Boolean,
    onLoadMoreArtists: () -> Unit,
    onRequestArtistSuggestions: (genres: List<String>) -> Unit,
    onFinish: (artists: List<String>, genres: List<String>, discovery: DiscoveryLevel) -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(STEP_DEVICE) }
    var discovery by rememberSaveable { mutableStateOf(initialDiscovery) }
    val selectedArtists = remember {
        mutableStateListOf<String>().apply {
            addAll(initialArtists.take(MAX_ARTISTS))
        }
    }
    val selectedGenres = remember {
        mutableStateListOf<String>().apply {
            addAll(GenreCatalog.sanitize(initialGenres))
        }
    }

    // The device step has no back action; later steps can return one page.
    BackHandler(enabled = step > STEP_DEVICE) {
        step = (step - 1).coerceAtLeast(STEP_DEVICE)
    }

    fun goToArtists() {
        onRequestArtistSuggestions(selectedGenres.toList())
        step = STEP_ARTISTS
    }

    fun finish() {
        onFinish(selectedArtists.toList(), selectedGenres.toList(), discovery)
    }

    val motion = LocalMotion.current
    val slidePx = with(LocalDensity.current) { motion.slide.dp.roundToPx() }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (step > STEP_DEVICE) {
                            IconButton(
                                onClick = { step -= 1 },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.content_back)
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.setup_step, step + 1, STEP_COUNT),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    StepProgress(step = step)
                    Spacer(Modifier.height(18.dp))
                }

                AnimatedContent(
                    targetState = step,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clipToBounds(),
                    transitionSpec = {
                        val forward = targetState > initialState
                        (
                            fadeIn(motion.spec(motion.medium)) +
                                slideInHorizontally(motion.spec(motion.medium)) {
                                    if (forward) slidePx else -slidePx
                                }
                            ).togetherWith(
                            fadeOut(motion.spec(motion.short)) +
                                slideOutHorizontally(motion.spec(motion.short)) {
                                    if (forward) -slidePx else slidePx
                                }
                        )
                    },
                    contentAlignment = Alignment.TopStart,
                    label = "setup-step"
                ) { current ->
                    when (current) {
                        STEP_DEVICE -> DeviceStep(
                            profile = deviceProfile,
                            modifier = Modifier.fillMaxSize()
                        )

                        STEP_GENRES -> GenreStep(
                            selected = selectedGenres,
                            discovery = discovery,
                            onDiscoveryChange = { discovery = it },
                            modifier = Modifier.fillMaxSize()
                        )

                        else -> ArtistStep(
                            selected = selectedArtists,
                            suggestions = if (selectedGenres.isEmpty()) {
                                suggestions
                            } else {
                                genreSuggestions
                            },
                            hasGenres = selectedGenres.isNotEmpty(),
                            isLoading = isLoadingGenreSuggestions && selectedGenres.isNotEmpty(),
                            isLoadingMore = isLoadingMoreArtists,
                            canLoadMore = canLoadMoreArtists,
                            onLoadMore = onLoadMoreArtists,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > STEP_DEVICE) {
                        TextButton(
                            onClick = {
                                when (step) {
                                    STEP_ARTISTS -> finish()
                                    STEP_GENRES -> goToArtists()
                                    else -> step += 1
                                }
                            },
                            modifier = Modifier.height(52.dp),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Text(stringResource(R.string.onboarding_skip))
                        }
                    }
                    Button(
                        onClick = {
                            when (step) {
                                STEP_ARTISTS -> finish()
                                STEP_GENRES -> goToArtists()
                                else -> step += 1
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (step == STEP_ARTISTS) {
                                    R.string.setup_start
                                } else {
                                    R.string.setup_continue
                                }
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepProgress(step: Int) {
    val motion = LocalMotion.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(STEP_COUNT) { index ->
            val color by animateColorAsState(
                targetValue = if (index <= step) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                animationSpec = motion.spec(motion.short),
                label = "setup-progress-$index"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun coverQualityLabel(quality: CoverQuality): String = stringResource(
    when (quality) {
        CoverQuality.LOW -> R.string.cover_low
        CoverQuality.MEDIUM -> R.string.cover_medium
        CoverQuality.HIGH -> R.string.cover_high
    }
)

@Composable
private fun DeviceStep(
    profile: DeviceProfile,
    modifier: Modifier = Modifier
) {
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(8.dp))
        DeviceHero()
        Text(
            text = stringResource(R.string.setup_device_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 18.dp)
        )
        Text(
            text = stringResource(R.string.setup_device_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        Spacer(Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DeviceSummaryTile(
                icon = Icons.Default.Tune,
                label = stringResource(R.string.setup_device_mode_short),
                value = stringResource(
                    if (profile.liteByDefault) {
                        R.string.setup_device_mode_lite_value
                    } else {
                        R.string.setup_device_mode_full_value
                    }
                ),
                highlight = true,
                modifier = Modifier.weight(1f)
            )
            DeviceSummaryTile(
                icon = Icons.Default.PhoneAndroid,
                label = stringResource(R.string.setup_device_class_short),
                value = deviceTierLabel(profile.tier),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DeviceSummaryTile(
                icon = Icons.Default.Image,
                label = stringResource(R.string.setup_device_cover_short),
                value = coverQualityLabel(profile.defaultCoverQuality),
                modifier = Modifier.weight(1f)
            )
            DeviceSummaryTile(
                icon = Icons.Default.LibraryMusic,
                label = stringResource(R.string.setup_device_seeds),
                value = stringResource(
                    R.string.setup_device_seeds_value,
                    profile.personalSeedLimit
                ),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))
        DeviceDetails(
            profile = profile,
            expanded = detailsExpanded,
            onToggle = { detailsExpanded = !detailsExpanded }
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Settings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.setup_device_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DeviceHero() {
    Box(modifier = Modifier.size(84.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(30.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
                .padding(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun DeviceSummaryTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (highlight) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (highlight) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlight) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onBackground
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DeviceDetails(
    profile: DeviceProfile,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val motion = LocalMotion.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.size(10.dp))
            Text(
                text = stringResource(R.string.setup_device_details),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) {
                    Icons.Default.ExpandLess
                } else {
                    Icons.Default.ExpandMore
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = motion.spec(motion.medium)) +
                fadeIn(animationSpec = motion.spec(motion.short)),
            exit = shrinkVertically(animationSpec = motion.spec(motion.short)) +
                fadeOut(animationSpec = motion.spec(motion.short))
        ) {
            Column(
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
            ) {
                DeviceDetailRow(
                    label = stringResource(R.string.setup_device_model),
                    value = profile.model.ifBlank {
                        stringResource(R.string.setup_device_model_unknown)
                    }
                )
                DeviceDetailRow(
                    label = stringResource(R.string.setup_device_tier),
                    value = deviceTierLabel(profile.tier)
                )
                DeviceDetailRow(
                    label = stringResource(R.string.setup_device_ram),
                    value = stringResource(
                        R.string.setup_device_ram_value,
                        profile.totalRamBytes.toFloat() / (1024f * 1024f * 1024f)
                    )
                )
                DeviceDetailRow(
                    label = stringResource(R.string.setup_device_cores),
                    value = stringResource(R.string.setup_device_cores_value, profile.cores)
                )
                DeviceDetailRow(
                    label = stringResource(R.string.setup_device_mode),
                    value = stringResource(
                        if (profile.liteByDefault) {
                            R.string.setup_device_mode_lite
                        } else {
                            R.string.setup_device_mode_full
                        }
                    )
                )
                DeviceDetailRow(
                    label = stringResource(R.string.setup_device_cover),
                    value = coverQualityLabel(profile.defaultCoverQuality)
                )
                DeviceDetailRow(
                    label = stringResource(R.string.setup_device_seeds),
                    value = stringResource(
                        R.string.setup_device_seeds_value,
                        profile.personalSeedLimit
                    )
                )
            }
        }
    }
}

@Composable
private fun DeviceDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GenreStep(
    selected: androidx.compose.runtime.snapshots.SnapshotStateList<String>,
    discovery: DiscoveryLevel,
    onDiscoveryChange: (DiscoveryLevel) -> Unit,
    modifier: Modifier = Modifier
) {
    val genreScroll = rememberScrollState()
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            GenreSelector(
                selected = selected,
                scrollState = genreScroll,
                modifier = Modifier.fillMaxSize()
            ) {
                DiscoveryCard(
                    discovery = discovery,
                    onDiscoveryChange = onDiscoveryChange
                )
            }
            if (genreScroll.canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun DiscoveryCard(
    discovery: DiscoveryLevel,
    onDiscoveryChange: (DiscoveryLevel) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_discovery_title),
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = stringResource(R.string.settings_discovery_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DiscoveryPill(
                label = stringResource(R.string.discovery_familiar),
                selected = discovery == DiscoveryLevel.FAMILIAR,
                onClick = { onDiscoveryChange(DiscoveryLevel.FAMILIAR) }
            )
            DiscoveryPill(
                label = stringResource(R.string.discovery_balanced),
                selected = discovery == DiscoveryLevel.BALANCED,
                onClick = { onDiscoveryChange(DiscoveryLevel.BALANCED) }
            )
            DiscoveryPill(
                label = stringResource(R.string.discovery_discover),
                selected = discovery == DiscoveryLevel.DISCOVER,
                onClick = { onDiscoveryChange(DiscoveryLevel.DISCOVER) }
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(discoveryDescription(discovery)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.heightIn(min = 32.dp)
        )
    }
}

private fun discoveryDescription(level: DiscoveryLevel): Int = when (level) {
    DiscoveryLevel.FAMILIAR -> R.string.discovery_familiar_desc
    DiscoveryLevel.BALANCED -> R.string.discovery_balanced_desc
    DiscoveryLevel.DISCOVER -> R.string.discovery_discover_desc
}

@Composable
private fun DiscoveryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterPill(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun ArtistStep(
    selected: androidx.compose.runtime.snapshots.SnapshotStateList<String>,
    suggestions: List<ArtistSuggestion>,
    hasGenres: Boolean,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = stringResource(
                if (hasGenres) {
                    R.string.onboarding_subtitle_genres
                } else {
                    R.string.onboarding_subtitle
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = stringResource(
                R.string.onboarding_selected,
                selected.size,
                MAX_ARTISTS
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 10.dp, bottom = 12.dp)
        )
        ArtistSelector(
            selected = selected,
            suggestions = suggestions,
            isLoading = isLoading,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            onLoadMore = onLoadMore,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}
