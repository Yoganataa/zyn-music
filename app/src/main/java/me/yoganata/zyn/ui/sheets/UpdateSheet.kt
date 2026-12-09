package me.yoganata.zyn.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
 * One bottom sheet for the whole update flow: check result, release notes,
 * download progress, install, and errors. Dismissing during a download only
 * hides the sheet; the transfer keeps running and the banner shows progress.
 */
@Composable
fun UpdateSheet(
    state: UpdateUiState,
    onDismissRequest: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onRetry: () -> Unit,
    onCancelDownload: () -> Unit,
    onLater: () -> Unit,
    onIgnoreVersion: () -> Unit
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

    AppBottomSheet(onDismissRequest = onDismissRequest) {
        SheetHeader(title = title)
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState())
        ) {
            when (state) {
                UpdateUiState.Hidden -> Unit
                UpdateUiState.Checking -> Text(
                    stringResource(R.string.update_checking_message)
                )
                UpdateUiState.UpToDate -> Text(
                    stringResource(
                        R.string.update_up_to_date_message,
                        BuildConfig.VERSION_NAME
                    )
                )
                is UpdateUiState.Available -> UpdateAvailableContent(state)
                is UpdateUiState.Downloading -> UpdateDownloadingContent(state)
                is UpdateUiState.Ready -> Text(
                    stringResource(R.string.update_ready_message, state.info.versionName)
                )
                is UpdateUiState.Error -> Text(stringResource(state.messageRes))
            }
        }
        Spacer(Modifier.height(12.dp))

        when (state) {
            UpdateUiState.Hidden -> Unit
            UpdateUiState.Checking -> TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.update_download_cancel))
            }
            UpdateUiState.UpToDate -> Button(
                onClick = onDismissRequest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.update_close))
            }
            is UpdateUiState.Available -> {
                Button(
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.update_download))
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    TextButton(onClick = onLater) {
                        Text(stringResource(R.string.update_later))
                    }
                    TextButton(onClick = onIgnoreVersion) {
                        Text(stringResource(R.string.update_ignore_version))
                    }
                }
            }
            is UpdateUiState.Downloading -> {
                TextButton(
                    onClick = onCancelDownload,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.update_download_cancel))
                }
            }
            is UpdateUiState.Ready -> {
                Button(
                    onClick = onInstall,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.update_install))
                }
                TextButton(onClick = onDismissRequest) {
                    Text(stringResource(R.string.update_later))
                }
            }
            is UpdateUiState.Error -> {
                if (state.canRetry) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.update_retry))
                    }
                }
                TextButton(onClick = onDismissRequest) {
                    Text(stringResource(R.string.update_close))
                }
            }
        }
    }
}

@Composable
private fun UpdateAvailableContent(state: UpdateUiState.Available) {
    val noteLines = remember(state.info.notes) { parseReleaseNotes(state.info.notes) }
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
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

@Composable
private fun UpdateDownloadingContent(state: UpdateUiState.Downloading) {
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
