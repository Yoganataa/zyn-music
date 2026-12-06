package me.yoganata.zyn.ui

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.yoganata.zyn.BuildConfig
import me.yoganata.zyn.R
import me.yoganata.zyn.data.local.AppPreferences
import me.yoganata.zyn.data.update.UpdateChecker
import me.yoganata.zyn.data.update.UpdateDownloader
import me.yoganata.zyn.data.update.UpdateInfo
import me.yoganata.zyn.data.update.UpdateInstaller
import me.yoganata.zyn.util.hasNetwork

/**
 * Owns the update dialog state and the once-per-day silent check. The silent
 * path never opens the dialog; it only raises a badge and a snackbar hint.
 */
class UpdateController(
    context: Context,
    private val scope: CoroutineScope,
    private val prefs: AppPreferences,
    private val onStatus: (UiMessage) -> Unit
) {

    private val appContext = context.applicationContext
    private val checker = UpdateChecker()

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Hidden)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private val _available = MutableStateFlow<UpdateInfo?>(null)
    val availableUpdate: StateFlow<UpdateInfo?> = _available.asStateFlow()

    /** Version found by the silent check, consumed once by the snackbar. */
    private val _silentUpdate = MutableStateFlow<String?>(null)
    val silentUpdate: StateFlow<String?> = _silentUpdate.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    /** Silent startup check: at most once per day, and never for a dismissed version. */
    fun checkSilently(now: Long = System.currentTimeMillis()) {
        if (!BuildConfig.HAS_UPDATER) return
        if (!appContext.hasNetwork()) return
        if (!UpdatePolicy.shouldCheck(prefs.lastUpdateCheckAt, now)) return
        if (checkJob?.isActive == true) return
        prefs.lastUpdateCheckAt = now
        checkJob = scope.launch {
            try {
                val info = checker.fetchLatest() ?: return@launch
                if (info.versionName == prefs.dismissedUpdateVersion) return@launch
                _available.value = info
                _silentUpdate.value = info.versionName
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Silent update check failed", e)
            }
        }
    }

    /** Manual check from Settings; this one is allowed to open the dialog. */
    fun checkForUpdates() {
        if (!BuildConfig.HAS_UPDATER) return
        val current = _state.value
        if (current is UpdateUiState.Checking || current is UpdateUiState.Downloading) return
        checkJob = scope.launch {
            _state.value = UpdateUiState.Checking
            try {
                val info = checker.fetchLatest()
                _available.value = info
                _state.value = if (info == null) {
                    UpdateUiState.UpToDate
                } else {
                    UpdateUiState.Available(info)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Failed to check for updates", e)
                _state.value = UpdateUiState.Error(
                    messageRes = R.string.update_check_failed,
                    canRetry = true
                )
            }
        }
    }

    fun downloadUpdate() {
        if (!BuildConfig.HAS_UPDATER) return
        val info = _available.value ?: return
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            _state.value = UpdateUiState.Downloading(info, 0f)
            try {
                val file = UpdateDownloader.download(appContext, info) { progress ->
                    val current = _state.value
                    if (current is UpdateUiState.Downloading) {
                        _state.value = current.copy(progress = progress)
                    }
                }
                _state.value = UpdateUiState.Ready(info, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Update download failed", e)
                _state.value = UpdateUiState.Error(
                    messageRes = R.string.update_download_failed,
                    canRetry = true
                )
            }
        }
    }

    fun installUpdate() {
        val ready = _state.value as? UpdateUiState.Ready ?: return
        if (!UpdateInstaller.canInstall(appContext)) {
            UpdateInstaller.openPermissionSettings(appContext)
            onStatus(UiMessage(R.string.update_permission_required))
            return
        }
        if (UpdateInstaller.install(appContext, ready.file)) {
            _state.value = UpdateUiState.Hidden
        } else {
            onStatus(UiMessage(R.string.update_install_failed))
        }
    }

    fun dismissUpdate() {
        checkJob?.cancel()
        downloadJob?.cancel()
        checkJob = null
        downloadJob = null
        prefs.dismissedUpdateVersion = _available.value?.versionName
        _available.value = null
        _silentUpdate.value = null
        _state.value = UpdateUiState.Hidden
    }

    /** Marks the silent-update snackbar as consumed. */
    fun clearSilentUpdate() {
        _silentUpdate.value = null
    }

    fun retryUpdate() {
        if (_available.value != null) downloadUpdate() else checkForUpdates()
    }
}
