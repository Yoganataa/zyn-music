package me.yoganata.zyn.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.yoganata.zyn.BuildConfig
import me.yoganata.zyn.R
import me.yoganata.zyn.data.update.parseReleaseNotes
import me.yoganata.zyn.ui.UpdateUiState
import kotlin.math.roundToInt

/**
 * APK update dialog. One dialog handles the whole flow: checking, showing the new
 * version, download progress, install readiness, and errors.
 */
@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onRetry: () -> Unit
) {
    if (state is UpdateUiState.Hidden) return

    val title = when (state) {
        UpdateUiState.Hidden -> return
        UpdateUiState.Checking -> stringResource(R.string.update_checking_title)
        UpdateUiState.UpToDate -> stringResource(R.string.update_up_to_date_title)
        is UpdateUiState.Available -> stringResource(R.string.update_available_title)
        is UpdateUiState.Downloading -> stringResource(R.string.update_downloading_title)
        is UpdateUiState.Ready -> stringResource(R.string.update_ready_title)
        is UpdateUiState.Error -> stringResource(R.string.update_error_title)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(title) },
        text = {
            when (state) {
                UpdateUiState.Hidden -> Unit
                UpdateUiState.Checking -> Text(stringResource(R.string.update_checking_message))
                UpdateUiState.UpToDate -> Text(
                    stringResource(
                        R.string.update_up_to_date_message,
                        BuildConfig.VERSION_NAME
                    )
                )
                is UpdateUiState.Available -> UpdateAvailableText(state)
                is UpdateUiState.Downloading -> UpdateDownloadingText(state)
                is UpdateUiState.Ready -> Text(
                    stringResource(R.string.update_ready_message, state.info.versionName)
                )
                is UpdateUiState.Error -> Text(stringResource(state.messageRes))
            }
        },
        confirmButton = {
            when (state) {
                UpdateUiState.Hidden -> Unit
                UpdateUiState.Checking -> Unit
                UpdateUiState.UpToDate -> TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.update_close))
                }
                is UpdateUiState.Available -> TextButton(onClick = onDownload) {
                    Text(stringResource(R.string.update_download))
                }
                is UpdateUiState.Downloading -> TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.update_download_cancel))
                }
                is UpdateUiState.Ready -> TextButton(onClick = onInstall) {
                    Text(stringResource(R.string.update_install))
                }
                is UpdateUiState.Error -> TextButton(
                    onClick = if (state.canRetry) onRetry else onDismiss
                ) {
                    Text(
                        stringResource(
                            if (state.canRetry) R.string.update_retry else R.string.update_close
                        )
                    )
                }
            }
        },
        dismissButton = {
            when (state) {
                UpdateUiState.Hidden -> Unit
                UpdateUiState.Checking -> TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.update_download_cancel))
                }
                UpdateUiState.UpToDate -> Unit
                is UpdateUiState.Available,
                is UpdateUiState.Downloading,
                is UpdateUiState.Ready -> TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.update_later))
                }
                is UpdateUiState.Error -> if (state.canRetry) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.update_close))
                    }
                }
            }
        }
    )
}

@Composable
private fun UpdateAvailableText(state: UpdateUiState.Available) {
    val noteLines = remember(state.info.notes) { parseReleaseNotes(state.info.notes) }
    Column {
        Text(
            stringResource(
                R.string.update_available_message,
                state.info.versionName,
                BuildConfig.VERSION_NAME
            )
        )
        if (noteLines.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.update_notes_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                noteLines.forEach { line ->
                    when {
                        line.heading -> Text(
                            text = line.text,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        line.bullet -> Row {
                            Text(
                                text = "\u2022",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        else -> Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateDownloadingText(state: UpdateUiState.Downloading) {
    Column {
        LinearProgressIndicator(
            progress = { state.progress },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(
                R.string.update_downloading_message,
                state.info.versionName,
                (state.progress * 100f).roundToInt()
            )
        )
    }
}
