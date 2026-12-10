package me.yoganata.zyn.ui

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.yoganata.zyn.data.remote.ChartsPage
import me.yoganata.zyn.data.remote.InnerTubeClient
import me.yoganata.zyn.data.remote.NewReleases
import org.json.JSONException
import java.io.IOException

/**
 * Owns the two YouTube Music discovery pages on Explore: new releases and the
 * country charts. Each page loads once on open and keeps its last good data
 * while a country change is in flight, so switching never blanks the screen.
 */
class ExploreDiscover(
    private val innerTube: InnerTubeClient,
    private val scope: CoroutineScope,
    private val hasNetwork: () -> Boolean
) {
    enum class Page { NONE, NEW_RELEASES, CHARTS }

    data class NewReleasesState(
        val isLoading: Boolean = false,
        val failed: Boolean = false,
        val data: NewReleases? = null
    )

    data class ChartsState(
        val isLoading: Boolean = false,
        val failed: Boolean = false,
        val data: ChartsPage? = null
    )

    private val _page = MutableStateFlow(Page.NONE)
    val page: StateFlow<Page> = _page.asStateFlow()

    private val _newReleases = MutableStateFlow(NewReleasesState())
    val newReleases: StateFlow<NewReleasesState> = _newReleases.asStateFlow()

    private val _charts = MutableStateFlow(ChartsState())
    val charts: StateFlow<ChartsState> = _charts.asStateFlow()

    private var newReleasesJob: Job? = null
    private var chartsJob: Job? = null

    fun openNewReleases() {
        _page.value = Page.NEW_RELEASES
        if (_newReleases.value.data == null) loadNewReleases()
    }

    fun openCharts() {
        _page.value = Page.CHARTS
        if (_charts.value.data == null) loadCharts()
    }

    fun closePage() {
        _page.value = Page.NONE
    }

    fun loadNewReleases(force: Boolean = false) {
        if (newReleasesJob?.isActive == true) return
        if (!force && _newReleases.value.data != null) return
        if (!hasNetwork()) {
            _newReleases.value = NewReleasesState(failed = true)
            return
        }
        newReleasesJob = scope.launch {
            _newReleases.value = _newReleases.value.copy(isLoading = true, failed = false)
            try {
                val releases = innerTube.fetchNewReleases()
                _newReleases.value = NewReleasesState(data = releases)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.w("Zyn", "New releases failed", e)
                _newReleases.value = _newReleases.value.copy(isLoading = false, failed = true)
            } catch (e: JSONException) {
                Log.w("Zyn", "New releases did not parse", e)
                _newReleases.value = _newReleases.value.copy(isLoading = false, failed = true)
            }
        }
    }

    /**
     * Loads the charts page for [countryCode], or the device region when null.
     * A country change keeps the old shelves visible until the new page lands.
     */
    fun loadCharts(countryCode: String? = null, force: Boolean = false) {
        if (!force && chartsJob?.isActive == true) return
        chartsJob?.cancel()
        val current = _charts.value.data
        if (!force && current != null && countryCode == null) return
        if (!hasNetwork()) {
            _charts.value = _charts.value.copy(isLoading = false, failed = true)
            return
        }
        chartsJob = scope.launch {
            _charts.value = _charts.value.copy(isLoading = true, failed = false)
            try {
                val page = innerTube.fetchCharts(countryCode)
                _charts.value = ChartsState(data = page, failed = page == null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.w("Zyn", "Charts failed", e)
                _charts.value = _charts.value.copy(isLoading = false, failed = true)
            } catch (e: JSONException) {
                Log.w("Zyn", "Charts did not parse", e)
                _charts.value = _charts.value.copy(isLoading = false, failed = true)
            }
        }
    }

    fun selectCountry(code: String) {
        if (_charts.value.data?.selectedCountryCode == code) return
        loadCharts(countryCode = code, force = true)
    }
}
