package me.yoganata.zyn.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Button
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.DeviceProfile
import me.yoganata.zyn.data.model.DiscoveryLevel
import me.yoganata.zyn.data.model.GenreCatalog
import me.yoganata.zyn.ui.components.FilterPill
import me.yoganata.zyn.ui.components.deviceTierLabel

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
    suggestions: List<String>,
    genreSuggestions: List<String>,
    isLoadingGenreSuggestions: Boolean,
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

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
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
                    Spacer(Modifier.size(44.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.setup_step, step + 1, STEP_COUNT),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            when (step) {
                STEP_DEVICE -> DeviceStep(
                    profile = deviceProfile,
                    modifier = Modifier.weight(1f)
                )
                STEP_GENRES -> GenreStep(
                    selected = selectedGenres,
                    discovery = discovery,
                    onDiscoveryChange = { discovery = it },
                    modifier = Modifier.weight(1f)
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
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > STEP_DEVICE) {
                    TextButton(
                        onClick = {
                            when (step) {
                                STEP_ARTISTS ->
                                    onFinish(emptyList(), selectedGenres.toList(), discovery)
                                STEP_GENRES -> goToArtists()
                                else -> step += 1
                            }
                        },
                        modifier = Modifier.height(52.dp)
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
                        .height(52.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        text = stringResource(
                            when (step) {
                                STEP_DEVICE, STEP_GENRES -> R.string.setup_continue
                                else -> R.string.setup_start
                            }
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceStep(
    profile: DeviceProfile,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text = stringResource(R.string.setup_device_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 18.dp)
        )
        Text(
            text = stringResource(R.string.setup_device_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 18.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surface,
                    RoundedCornerShape(22.dp)
                )
                .padding(horizontal = 18.dp, vertical = 6.dp)
        ) {
            DeviceFact(
                label = stringResource(R.string.setup_device_model),
                value = profile.model.ifBlank {
                    stringResource(R.string.setup_device_model_unknown)
                }
            )
            DeviceFact(
                label = stringResource(R.string.setup_device_tier),
                value = deviceTierLabel(profile.tier)
            )
            DeviceFact(
                label = stringResource(R.string.setup_device_ram),
                value = stringResource(
                    R.string.setup_device_ram_value,
                    profile.totalRamBytes.toFloat() / (1024f * 1024f * 1024f)
                )
            )
            DeviceFact(
                label = stringResource(R.string.setup_device_cores),
                value = stringResource(R.string.setup_device_cores_value, profile.cores)
            )
            DeviceFact(
                label = stringResource(R.string.setup_device_mode),
                value = stringResource(
                    if (profile.liteByDefault) {
                        R.string.setup_device_mode_lite
                    } else {
                        R.string.setup_device_mode_full
                    }
                )
            )
            DeviceFact(
                label = stringResource(R.string.setup_device_cover),
                value = stringResource(
                    R.string.setup_device_cover_value,
                    profile.defaultThumbnailPx
                )
            )
            DeviceFact(
                label = stringResource(R.string.setup_device_seeds),
                value = stringResource(
                    R.string.setup_device_seeds_value,
                    profile.personalSeedLimit
                )
            )
        }

        Text(
            text = stringResource(R.string.setup_device_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
        )
    }
}

@Composable
private fun DeviceFact(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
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
            fontWeight = FontWeight.SemiBold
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
    Column(modifier = modifier.fillMaxWidth()) {
        GenreSelector(
            selected = selected,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surface,
                    RoundedCornerShape(22.dp)
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_discovery_title),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = stringResource(R.string.settings_discovery_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DiscoveryPill(
                    label = stringResource(R.string.discovery_familiar),
                    selected = discovery == DiscoveryLevel.FAMILIAR,
                    onClick = { onDiscoveryChange(DiscoveryLevel.FAMILIAR) },
                    modifier = Modifier.weight(1f)
                )
                DiscoveryPill(
                    label = stringResource(R.string.discovery_balanced),
                    selected = discovery == DiscoveryLevel.BALANCED,
                    onClick = { onDiscoveryChange(DiscoveryLevel.BALANCED) },
                    modifier = Modifier.weight(1f)
                )
                DiscoveryPill(
                    label = stringResource(R.string.discovery_discover),
                    selected = discovery == DiscoveryLevel.DISCOVER,
                    onClick = { onDiscoveryChange(DiscoveryLevel.DISCOVER) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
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
    suggestions: List<String>,
    hasGenres: Boolean,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 8.dp)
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
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
        )
        Text(
            text = stringResource(
                R.string.onboarding_selected,
                selected.size,
                MAX_ARTISTS
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        ArtistSelector(
            selected = selected,
            suggestions = suggestions,
            isLoading = isLoading,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}
