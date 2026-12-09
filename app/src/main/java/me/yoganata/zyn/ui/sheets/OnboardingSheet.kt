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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PhoneAndroid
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.CoverQuality
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.local.DeviceTier
import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.GenreCatalog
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
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.setup_step, step + 1, STEP_COUNT),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            modifier = Modifier.height(56.dp),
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
                            .height(56.dp),
                        shape = CircleShape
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
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val compact = LocalConfiguration.current.screenWidthDp < 340 || density.fontScale > 1.15f
    val modeLevel = if (profile.liteByDefault) 3 else 1
    val classLevel = when (profile.tier) {
        DeviceTier.LOW -> 1
        DeviceTier.MID -> 2
        DeviceTier.HIGH, DeviceTier.FLAGSHIP -> 3
    }
    val coverLevel = when (profile.defaultCoverQuality) {
        CoverQuality.LOW -> 1
        CoverQuality.MEDIUM -> 2
        CoverQuality.HIGH -> 3
    }
    val seedsLevel = when (profile.personalSeedLimit) {
        3 -> 1
        4 -> 2
        else -> 3
    }
    val metrics = listOf(
        DeviceMetric(
            label = stringResource(R.string.setup_device_mode_short),
            value = stringResource(
                if (profile.liteByDefault) {
                    R.string.setup_device_mode_lite_value
                } else {
                    R.string.setup_device_mode_full_value
                }
            ),
            level = modeLevel,
            highlight = true
        ),
        DeviceMetric(
            label = stringResource(R.string.setup_device_class_short),
            value = deviceTierLabel(profile.tier),
            level = classLevel
        ),
        DeviceMetric(
            label = stringResource(R.string.setup_device_cover_short),
            value = coverQualityLabel(profile.defaultCoverQuality),
            level = coverLevel
        ),
        DeviceMetric(
            label = stringResource(R.string.setup_device_seeds),
            value = stringResource(
                R.string.setup_device_seeds_value,
                profile.personalSeedLimit
            ),
            level = seedsLevel
        )
    )

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(6.dp))
            DeviceRadar(size = if (compact) 118.dp else 160.dp)
            Text(
                text = stringResource(R.string.setup_device_title),
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(
                    top = if (compact) 14.dp else 18.dp,
                    start = 4.dp,
                    end = 4.dp
                )
            )
            Text(
                text = stringResource(R.string.setup_device_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(
                    top = 8.dp,
                    start = 8.dp,
                    end = 8.dp
                )
            )
            Spacer(Modifier.height(if (compact) 16.dp else 20.dp))

            DeviceMetrics(metrics = metrics, compact = compact)

            Spacer(Modifier.height(if (compact) 14.dp else 12.dp))
            DeviceDetails(
                profile = profile,
                expanded = detailsExpanded,
                onToggle = { detailsExpanded = !detailsExpanded }
            )
            Spacer(Modifier.height(if (compact) 14.dp else 12.dp))
            Text(
                text = stringResource(R.string.setup_device_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
        }
        if (compact && scroll.canScrollForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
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

@Composable
private fun DeviceMetrics(metrics: List<DeviceMetric>, compact: Boolean) {
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            metrics.forEach { metric ->
                DeviceSummaryTile(
                    label = metric.label,
                    value = metric.value,
                    level = metric.level,
                    highlight = metric.highlight,
                    wide = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            metrics.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { metric ->
                        DeviceSummaryTile(
                            label = metric.label,
                            value = metric.value,
                            level = metric.level,
                            highlight = metric.highlight,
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

private data class DeviceMetric(
    val label: String,
    val value: String,
    val level: Int,
    val highlight: Boolean = false
)

@Composable
private fun DeviceRadar(size: Dp = 200.dp) {
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val inner = MaterialTheme.colorScheme.surfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    Box(modifier = Modifier.size(size)) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val unit = this.size.minDimension / 2f
            drawCircle(color = outline, radius = unit * 0.95f, style = Stroke(width = 1.dp.toPx()))
            drawCircle(color = outline, radius = unit * 0.72f, style = Stroke(width = 1.dp.toPx()))
            drawCircle(color = inner, radius = unit * 0.44f)
            drawCircle(
                color = primary,
                radius = 3.5.dp.toPx(),
                center = Offset(cx, cy - unit * 0.95f)
            )
            drawCircle(
                color = primary.copy(alpha = 0.6f),
                radius = 3.dp.toPx(),
                center = Offset(cx - unit * 0.78f, cy + unit * 0.5f)
            )
            drawCircle(
                color = primary.copy(alpha = 0.45f),
                radius = 2.5.dp.toPx(),
                center = Offset(cx + unit * 0.68f, cy - unit * 0.12f)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(size * 0.44f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PhoneAndroid,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(size * 0.17f)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = size * 0.16f, y = size * 0.15f)
                .size(size * 0.18f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
                .padding(size * 0.015f)
                .clip(CircleShape)
                .background(primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(size * 0.09f)
            )
        }
    }
}

@Composable
private fun DeviceSummaryTile(
    label: String,
    value: String,
    level: Int,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    wide: Boolean = false
) {
    val shape = RoundedCornerShape(20.dp)
    val decorated = modifier
        .clip(shape)
        .background(
            if (highlight) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
        .then(
            if (highlight) {
                Modifier.border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    shape = shape
                )
            } else {
                Modifier
            }
        )
    if (wide) {
        Row(
            modifier = decorated.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                DeviceTileLabel(label = label, highlight = highlight)
                Spacer(Modifier.height(4.dp))
                DeviceTileValue(value = value)
            }
            Spacer(Modifier.width(12.dp))
            SignalBars(level = level, modifier = Modifier.width(84.dp))
        }
    } else {
        Column(modifier = decorated.padding(16.dp)) {
            DeviceTileLabel(label = label, highlight = highlight)
            Spacer(Modifier.height(6.dp))
            DeviceTileValue(value = value)
            Spacer(Modifier.height(12.dp))
            SignalBars(level = level, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DeviceTileLabel(label: String, highlight: Boolean) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = if (highlight) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
}

@Composable
private fun DeviceTileValue(value: String) {
    Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2
    )
}

@Composable
private fun SignalBars(level: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (index < level) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
            )
        }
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
                pillStyle = true,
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
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_discovery_title),
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = stringResource(discoveryDescription(discovery)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(Modifier.height(12.dp))
        val labels = listOf(
            stringResource(R.string.discovery_familiar),
            stringResource(R.string.discovery_balanced),
            stringResource(R.string.discovery_discover)
        )
        val levels = listOf(
            DiscoveryLevel.FAMILIAR,
            DiscoveryLevel.BALANCED,
            DiscoveryLevel.DISCOVER
        )
        val track = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(4.dp)
        if (discoverySegmentsFillRow(labels)) {
            Row(
                modifier = track,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                labels.forEachIndexed { index, label ->
                    DiscoveryOption(
                        label = label,
                        selected = discovery == levels[index],
                        onClick = { onDiscoveryChange(levels[index]) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            FlowRow(
                modifier = track,
                horizontalArrangement = Arrangement.spacedBy(
                    4.dp,
                    Alignment.CenterHorizontally
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                labels.forEachIndexed { index, label ->
                    DiscoveryOption(
                        label = label,
                        selected = discovery == levels[index],
                        onClick = { onDiscoveryChange(levels[index]) },
                        horizontalPadding = 14.dp
                    )
                }
            }
        }
    }
}

private fun discoveryDescription(level: DiscoveryLevel): Int = when (level) {
    DiscoveryLevel.FAMILIAR -> R.string.discovery_familiar_desc
    DiscoveryLevel.BALANCED -> R.string.discovery_balanced_desc
    DiscoveryLevel.DISCOVER -> R.string.discovery_discover_desc
}

/**
 * Equal segments only when every label still fits beside its neighbours at the
 * current font scale; otherwise the options wrap instead of clipping a label.
 */
@Composable
private fun discoverySegmentsFillRow(labels: List<String>): Boolean {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val widestLabelDp = labels.maxOf { label ->
        with(density) {
            measurer.measure(text = label, style = style).size.width.toDp().value
        }
    }
    val trackWidthDp = LocalConfiguration.current.screenWidthDp - 80f
    val segmentWidthDp = (trackWidthDp - 4f * (labels.size - 1)) / labels.size
    return segmentWidthDp >= widestLabelDp + 10f
}

@Composable
private fun DiscoveryOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 0.dp
) {
    val shape = CircleShape
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
        color = if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        maxLines = 1,
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                } else {
                    Color.Transparent
                }
            )
            .then(
                if (selected) {
                    Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 10.dp)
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
        Spacer(Modifier.height(16.dp))
        ArtistSlots(
            selected = selected,
            onRemove = { name -> selected.remove(name) }
        )
        Text(
            text = stringResource(
                R.string.onboarding_selected,
                selected.size,
                MAX_ARTISTS
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)
        )
        ArtistSelector(
            selected = selected,
            suggestions = suggestions,
            isLoading = isLoading,
            isLoadingMore = isLoadingMore,
            canLoadMore = canLoadMore,
            onLoadMore = onLoadMore,
            onboardingStyle = true,
            showSelectedRow = false,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun ArtistSlots(
    selected: List<String>,
    onRemove: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(MAX_ARTISTS) { index ->
            val name = selected.getOrNull(index)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                if (name == null) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color(0x667A7A86),
                            radius = size.minDimension / 2f - 2.dp.toPx(),
                            style = Stroke(
                                width = 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(4.dp.toPx(), 4.dp.toPx())
                                )
                            )
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(artistAvatarColor(name)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = artistInitials(name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(32.dp)
                            .clickable(role = Role.Button) { onRemove(name) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(
                                    R.string.onboarding_remove_artist,
                                    name
                                ),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
