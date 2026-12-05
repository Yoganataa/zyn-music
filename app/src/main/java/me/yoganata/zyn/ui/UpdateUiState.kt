package me.yoganata.zyn.ui

import me.yoganata.zyn.data.update.UpdateInfo
import java.io.File

/**
 * Update check and installation state. Used only in builds with updates
 * (github); the fdroid build never populates this state.
 */
sealed interface UpdateUiState {
    data object Hidden : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateUiState
    data class Ready(val info: UpdateInfo, val file: File) : UpdateUiState
    data class Error(val messageRes: Int, val canRetry: Boolean) : UpdateUiState
}
