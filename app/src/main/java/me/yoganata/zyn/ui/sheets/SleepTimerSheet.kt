package me.yoganata.zyn.ui.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.R

/** Common sleep-timer presets; one minute exists mainly for device checks. */
private val SLEEP_PRESETS = listOf(1, 5, 10, 15, 25, 30, 45, 60)

/** A day is plenty; keeps the custom field and delay math bounded. */
private const val MAX_SLEEP_MINUTES = 1440

/**
 * Sleep timer choices. A preset starts counting immediately; "End of this song"
 * replaces any countdown and pauses when the player advances by itself.
 */
@Composable
internal fun SleepTimerSheet(
    minutesLeft: Int?,
    atEndOfSong: Boolean,
    onSetMinutes: (Int) -> Unit,
    onSetEndOfSong: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val active = minutesLeft != null || atEndOfSong
    val subtitle = when {
        atEndOfSong -> stringResource(R.string.sleep_timer_end_of_song)
        minutesLeft != null ->
            stringResource(R.string.sleep_timer_minutes_left, minutesLeft)
        else -> stringResource(R.string.player_timer_off)
    }
    AppBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            title = stringResource(R.string.player_sleep_timer),
            subtitle = subtitle
        )
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
        ) {
            SleepDurationOptions(
                minutesLeft = minutesLeft,
                atEndOfSong = atEndOfSong,
                onSetMinutes = onSetMinutes,
                onClear = onClear
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        if (atEndOfSong) onClear() else onSetEndOfSong()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sleep_timer_end_of_song),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = stringResource(R.string.sleep_timer_end_of_song_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = atEndOfSong,
                    onCheckedChange = { checked ->
                        if (checked) onSetEndOfSong() else onClear()
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onClear,
                enabled = active
            ) {
                Text(stringResource(R.string.sleep_timer_clear))
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sleep_timer_close))
            }
        }
    }
}

/** Preset chips, one-minute steps, and a custom minute field. */
@Composable
private fun SleepDurationOptions(
    minutesLeft: Int?,
    atEndOfSong: Boolean,
    onSetMinutes: (Int) -> Unit,
    onClear: () -> Unit
) {
    var custom by remember { mutableStateOf(minutesLeft?.toString().orEmpty()) }
    val customValue = custom.toIntOrNull()
    Text(
        text = stringResource(R.string.sleep_timer_presets),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SLEEP_PRESETS.forEach { minutes ->
            FilterChip(
                selected = minutesLeft == minutes && !atEndOfSong,
                onClick = { onSetMinutes(minutes) },
                label = {
                    Text(stringResource(R.string.sleep_timer_minutes, minutes))
                }
            )
        }
    }
    if (minutesLeft != null && !atEndOfSong) {
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    if (minutesLeft > 1) onSetMinutes(minutesLeft - 1) else onClear()
                }
            ) {
                Text(stringResource(R.string.sleep_timer_minus_one))
            }
            OutlinedButton(
                onClick = {
                    onSetMinutes((minutesLeft + 1).coerceAtMost(MAX_SLEEP_MINUTES))
                }
            ) {
                Text(stringResource(R.string.sleep_timer_plus_one))
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Text(
        text = stringResource(R.string.sleep_timer_custom),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = custom,
            onValueChange = { input ->
                custom = input.filter { it.isDigit() }.take(4)
            },
            placeholder = { Text(stringResource(R.string.sleep_timer_custom_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = { customValue?.let(onSetMinutes) },
            enabled = customValue != null && customValue in 1..MAX_SLEEP_MINUTES
        ) {
            Text(stringResource(R.string.sleep_timer_set))
        }
    }
}
