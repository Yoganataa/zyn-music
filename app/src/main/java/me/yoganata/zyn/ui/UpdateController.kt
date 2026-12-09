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
 * Owns the update flow. A silent startup check raises [availableUpdate] and a
 * Home banner; it never opens the sheet. The sheet is opened from that banner
 * or from Settings, and the download keeps running while the sheet is visible.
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

    private val _sheetVisible = MutableStateFlow(false)
    val sheetVisible: StateFlow<Boolean> = _sheetVisible.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    /** Silent startup check: at most once per day, and never for a dismissed version. */
    fun checkSilently(now: Long = System.currentTimeMillis()) {
        if (!BuildConfig.HAS_UPDATER) return
        if (!appContext.hasNetwork()) return
        if (!UpdatePolicy.shouldCheck(prefs.lastUpdateCheckAt, now)) return
        if (checkJob?.isActive == true) return
        checkJob = scope.launch {
            try {
                val info = checker.fetchLatest()
                // Record the attempt only after a successful response so a
                // transient network failure retries on the next launch.
                prefs.lastUpdateCheckAt = now
                if (info == null) return@launch
                if (info.versionName == prefs.dismissedUpdateVersion) return@launch
                _available.value = info
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Zyn", "Silent update check failed", e)
            }
        }
    }

    /** Manual check from Settings; this one opens the sheet. */
    fun checkForUpdates() {
        if (!BuildConfig.HAS_UPDATER) return
        val current = _state.value
        if (current is UpdateUiState.Checking || current is UpdateUiState.Downloading) return
        _sheetVisible.value = true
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

    /** Opens the sheet for a version found by the silent check or a manual check. */
    fun showUpdateSheet() {
        if (!BuildConfig.HAS_UPDATER) return
        val info = _available.value
        if (info == null) {
            checkForUpdates()
            return
        }
        if (_state.value is UpdateUiState.Hidden) {
            _state.value = UpdateUiState.Available(info)
        }
        _sheetVisible.value = true
    }

    /**
     * Hides the sheet without forgetting the available version or the banner.
     * A running download keeps going and reports progress through the banner;
     * only [cancelUpdateDownload] stops it.
     */
    fun hideUpdateSheet() {
        if (_state.value is UpdateUiState.Checking) {
            checkJob?.cancel()
            _state.value = UpdateUiState.Hidden
        }
        _sheetVisible.value = false
    }

    fun downloadUpdate() {
        if (!BuildConfig.HAS_UPDATER) return
        val info = _available.value ?: return
        if (downloadJob?.isActive == true) return
        _sheetVisible.value = true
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

    fun cancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = UpdateUiState.Hidden
        _sheetVisible.value = false
    }

    fun installUpdate() {
        val ready = _state.value as? UpdateUiState.Ready ?: return
        if (!UpdateInstaller.canInstall(appContext)) {
            UpdateInstaller.openPermissionSettings(appContext)
            onStatus(UiMessage(R.string.update_permission_required))
            return
        }
        if (UpdateInstaller.install(appContext, ready.file)) {
            _available.value = null
            _state.value = UpdateUiState.Hidden
            _sheetVisible.value = false
        } else {
            onStatus(UiMessage(R.string.update_install_failed))
        }
    }

    /** Stops showing this version until a newer one appears. */
    fun ignoreUpdateVersion() {
        prefs.dismissedUpdateVersion = _available.value?.versionName
        _available.value = null
        _state.value = UpdateUiState.Hidden
        _sheetVisible.value = false
    }

    fun retryUpdate() {
        if (_available.value != null) downloadUpdate() else checkForUpdates()
    }
}
