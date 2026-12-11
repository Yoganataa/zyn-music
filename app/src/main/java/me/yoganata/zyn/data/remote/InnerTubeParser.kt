package me.yoganata.zyn.data.remote

import me.yoganata.zyn.data.model.ArtistSuggestion
import me.yoganata.zyn.data.model.CollectionSummary
import me.yoganata.zyn.data.model.HomeChip
import me.yoganata.zyn.data.model.PlaylistSummary
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.util.Formatters
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * Pure `org.json` parser for YouTube Music InnerTube responses.
 * It is separate from the network layer so it can be tested with JVM unit tests without Android runtime.
 */
object InnerTubeParser {

    /**
     * Audio stream candidate extracted from `streamingData.adaptiveFormats`.
     */
    data class AudioCandidate(
        val url: String,
        val bitrate: Int,
        val isOpus: Boolean
    )

    /**
     * Walks the `search` or `browse` response JSON tree to extract a [Song] list.
     */
    fun parseSongsFromJsonTree(node: Any?, out: MutableList<Song> = mutableListOf()): List<Song> {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer")) {
                    parseListItem(node.getJSONObject("musicResponsiveListItemRenderer"))?.let { out.add(it) }
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        parseSongsFromJsonTree(node.opt(keys.next()), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    parseSongsFromJsonTree(node.opt(i), out)
                }
            }
        }
        return out
    }

    /**
     * Walks an artist-filtered `search` response to extract a [ArtistSuggestion]
     * list. Each row carries the artist's name and square profile image.
     */
    fun parseArtistsFromJsonTree(
        node: Any?,
        out: MutableList<ArtistSuggestion> = mutableListOf()
    ): List<ArtistSuggestion> {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer")) {
                    parseArtistItem(node.getJSONObject("musicResponsiveListItemRenderer"))
                        ?.let { out.add(it) }
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        parseArtistsFromJsonTree(node.opt(keys.next()), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    parseArtistsFromJsonTree(node.opt(i), out)
                }
            }
        }
        return out
    }

    private fun parseArtistItem(item: JSONObject): ArtistSuggestion? {
        val flexCols = item.optJSONArray("flexColumns") ?: return null
        val name = extractRunsText(flexCols.optJSONObject(0))?.trim().orEmpty()
        if (name.isEmpty()) return null
        val thumbs = item.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        return ArtistSuggestion(
            name = name,
            imageUrl = pickThumbnailUrl(thumbs)
        )
    }

    /**
     * Walks a playlist-filtered `search` response. Only rows that carry a `VL`
     * browse id are kept, so a stray song or artist card cannot leak into the
     * playlist section.
     */
    fun parsePlaylistSummariesFromJsonTree(
        node: Any?,
        out: MutableList<PlaylistSummary> = mutableListOf()
    ): List<PlaylistSummary> {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer")) {
                    parsePlaylistSummary(node.getJSONObject("musicResponsiveListItemRenderer"))
                        ?.let { out.add(it) }
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        parsePlaylistSummariesFromJsonTree(node.opt(keys.next()), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    parsePlaylistSummariesFromJsonTree(node.opt(i), out)
                }
            }
        }
        return out
    }

    /**
     * Walks an album- or artist-filtered search response. Only rows whose
     * browse id matches the requested kind are kept, so a playlist card cannot
     * leak into the album section.
     */
    fun parseCollectionsFromJsonTree(
        node: Any?,
        kind: CollectionSummary.Kind,
        out: MutableList<CollectionSummary> = mutableListOf()
    ): List<CollectionSummary> {
        when (node) {
            is JSONObject -> {
                when {
                    node.has("musicResponsiveListItemRenderer") ->
                        parseCollectionItem(node.getJSONObject("musicResponsiveListItemRenderer"), kind)
                            ?.let { out.add(it) }
                    node.has("musicTwoRowItemRenderer") ->
                        parseTwoRowCollection(node.getJSONObject("musicTwoRowItemRenderer"), kind)
                            ?.let { out.add(it) }
                    else -> {
                        val keys = node.keys()
                        while (keys.hasNext()) {
                            parseCollectionsFromJsonTree(node.opt(keys.next()), kind, out)
                        }
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    parseCollectionsFromJsonTree(node.opt(i), kind, out)
                }
            }
        }
        return out
    }

    private fun parseCollectionItem(item: JSONObject, kind: CollectionSummary.Kind): CollectionSummary? {
        val browseId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            .orEmpty()
        if (!browseId.matchesKind(kind)) return null
        val flexCols = item.optJSONArray("flexColumns") ?: return null
        val title = extractAllRunsText(flexCols.optJSONObject(0))?.trim().orEmpty()
        if (title.isEmpty()) return null
        val subtitle = extractAllRunsText(flexCols.optJSONObject(1))?.trim().orEmpty()
        val thumbs = item.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        return CollectionSummary(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = pickThumbnailUrl(thumbs),
            kind = kind
        )
    }

    private fun parseTwoRowCollection(
        item: JSONObject,
        kind: CollectionSummary.Kind
    ): CollectionSummary? {
        val browseId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            .orEmpty()
        if (!browseId.matchesKind(kind)) return null
        val title = extractTextNode(item.optJSONObject("title"))?.trim().orEmpty()
        if (title.isEmpty()) return null
        val subtitle = extractTextNode(item.optJSONObject("subtitle"))?.trim().orEmpty()
        // Album and artist cards on browse pages wrap the image in
        // `thumbnailRenderer`; search rows use a bare `thumbnail`.
        val thumbs = item.optJSONObject("thumbnailRenderer")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?: item.optJSONObject("thumbnail")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
        return CollectionSummary(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = pickThumbnailUrl(thumbs),
            kind = kind
        )
    }

    private fun String.matchesKind(kind: CollectionSummary.Kind): Boolean = when (kind) {
        CollectionSummary.Kind.ALBUM -> startsWith("MPRE")
        CollectionSummary.Kind.ARTIST -> startsWith("UC")
    }

    private fun extractAllRunsText(colObj: JSONObject?): String? {
        val runs = colObj
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs") ?: return null
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }.ifBlank { null }
    }

    private fun extractTextNode(node: JSONObject?): String? {
        node?.optString("simpleText")?.takeIf { it.isNotBlank() }?.let { return it }
        val runs = node?.optJSONArray("runs") ?: return null
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }.ifBlank { null }
    }

    private fun parsePlaylistSummary(item: JSONObject): PlaylistSummary? {
        val browseId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            .orEmpty()
        if (!browseId.startsWith("VL")) return null
        val flexCols = item.optJSONArray("flexColumns") ?: return null
        val title = extractRunsText(flexCols.optJSONObject(0))?.trim().orEmpty()
        if (title.isEmpty()) return null
        val subtitleRuns = flexCols.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
        val subtitle = buildString {
            if (subtitleRuns != null) {
                for (i in 0 until subtitleRuns.length()) {
                    append(subtitleRuns.optJSONObject(i)?.optString("text").orEmpty())
                }
            }
        }.trim()
        val author = subtitleRuns?.optJSONObject(0)?.optString("text")
            ?.takeIf { it.isNotBlank() }
            ?: "YouTube Music"
        val thumbs = item.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        return PlaylistSummary(
            browseId = browseId,
            title = title,
            author = author,
            subtitle = subtitle,
            thumbnailUrl = pickThumbnailUrl(thumbs)
        )
    }

    /**
     * Reads mood/genre chips (`chipCloudChipRenderer`) from the Home response.
     * Each chip carries `browseEndpoint.params`, used to load a specific mood
     * feed such as "Chill" or "Focus".
     */
    fun parseHomeChips(node: Any?): List<HomeChip> {
        val out = mutableListOf<HomeChip>()
        collectHomeChips(node, out)
        return out
            .filter { it.label.isNotBlank() }
            .distinctBy { "${it.label}|${it.params.orEmpty()}" }
            .take(12)
    }

    private fun collectHomeChips(node: Any?, out: MutableList<HomeChip>) {
        when (node) {
            is JSONObject -> {
                if (node.has("chipCloudChipRenderer")) {
                    parseChip(node.getJSONObject("chipCloudChipRenderer"))?.let { out.add(it) }
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        collectHomeChips(node.opt(keys.next()), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectHomeChips(node.opt(i), out)
                }
            }
        }
    }

    private fun parseChip(chip: JSONObject): HomeChip? {
        val label = chip.optJSONObject("text")
            ?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optString("text")
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val endpoint = chip.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
        val params = endpoint?.optString("params")?.takeIf { it.isNotBlank() }
        val browseId = endpoint?.optString("browseId")?.takeIf { it.isNotBlank() }
        return HomeChip(
            id = params ?: label,
            label = label,
            browseId = browseId,
            params = params
        )
    }

    /**
     * Walks the `next` (radio/queue) response to extract
     * `playlistPanelVideoRenderer` entries into a [Song] list.
     */
    fun parsePlaylistPanelSongs(node: Any?): List<Song> {
        val out = mutableListOf<Song>()
        collectPlaylistPanelSongs(node, out)
        return out.distinctBy { it.videoId }
    }

    private fun collectPlaylistPanelSongs(node: Any?, out: MutableList<Song>) {
        when (node) {
            is JSONObject -> {
                if (node.has("playlistPanelVideoRenderer")) {
                    parsePlaylistPanelItem(node.getJSONObject("playlistPanelVideoRenderer"))?.let { out.add(it) }
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        collectPlaylistPanelSongs(node.opt(keys.next()), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectPlaylistPanelSongs(node.opt(i), out)
                }
            }
        }
    }

    /** One playlist entry from the YouTube Music charts page. */
    data class BrowsePlaylist(val title: String, val playlistId: String)

    /**
     * Reads a search/browse continuation token. Search shelves use
     * `nextContinuationData`; radio queues use `nextRadioContinuationData`.
     */
    fun parseContinuationToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("nextContinuationData")?.let {
                    it.optString("continuation").takeIf { token -> token.isNotBlank() }?.let { token ->
                        return token
                    }
                }
                node.optJSONObject("continuationCommand")?.let {
                    it.optString("token").takeIf { token -> token.isNotBlank() }?.let { token ->
                        return token
                    }
                }
                node.optJSONObject("nextRadioContinuationData")?.let {
                    it.optString("continuation").takeIf { token -> token.isNotBlank() }?.let { token ->
                        return token
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    parseContinuationToken(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    parseContinuationToken(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    /**
     * Reads the first playlist card from a browse response. Chart pages link to
     * "Trending 20" and mood pages link to their playlist shelves; both use a
     * `VL` browse id that can be opened as a playlist.
     */
    fun parseBrowsePlaylist(node: Any?): BrowsePlaylist? {
        when (node) {
            is JSONObject -> {
                if (node.has("musicTwoRowItemRenderer")) {
                    val item = node.getJSONObject("musicTwoRowItemRenderer")
                    val browseId = item.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?.optString("browseId")
                        .orEmpty()
                    if (browseId.startsWith("VL")) {
                        val title = item.optJSONObject("title")
                            ?.optJSONArray("runs")
                            ?.optJSONObject(0)
                            ?.optString("text")
                            ?.takeIf { it.isNotBlank() }
                            ?: "Trending"
                        return BrowsePlaylist(title = title, playlistId = browseId)
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    parseBrowsePlaylist(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    parseBrowsePlaylist(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    /**
     * Reads `FEmusic_new_releases`. The page mixes album/single cards and video
     * cards in separate carousels; each carousel is classified by its first
     * card's navigation target instead of the localized section title.
     */
    fun parseNewReleases(node: Any?): NewReleases {
        val albums = mutableListOf<CollectionSummary>()
        val videos = mutableListOf<Song>()
        val sections = browseSectionList(node) ?: return NewReleases(emptyList(), emptyList())
        for (i in 0 until sections.length()) {
            val contents = sections.optJSONObject(i)
                ?.optJSONObject("musicCarouselShelfRenderer")
                ?.optJSONArray("contents")
                ?: continue
            val first = contents.optJSONObject(0)
                ?.optJSONObject("musicTwoRowItemRenderer")
                ?: continue
            val nav = first.optJSONObject("navigationEndpoint") ?: continue
            when {
                nav.optJSONObject("browseEndpoint") != null ->
                    albums += parseCollectionsFromJsonTree(contents, CollectionSummary.Kind.ALBUM)
                nav.optJSONObject("watchEndpoint") != null ->
                    videos += parseTwoRowSongs(contents)
            }
        }
        return NewReleases(
            albums = albums.distinctBy { it.browseId },
            videos = videos.distinctBy { it.videoId }
        )
    }

    /**
     * Reads `FEmusic_charts` for the selected country. The country menu is a
     * form: each option's `formItemEntityKey` maps to a
     * `musicFormBooleanChoice` mutation that carries the two-letter code to
     * send back as `formData.selectedValues`.
     */
    fun parseChartsPage(node: Any?): ChartsPage? {
        if (node !is JSONObject) return null
        val sections = browseSectionList(node) ?: return null
        val choices = mutableMapOf<String, Pair<String, Boolean>>()
        val mutations = node.optJSONObject("frameworkUpdates")
            ?.optJSONObject("entityBatchUpdate")
            ?.optJSONArray("mutations")
        if (mutations != null) {
            for (i in 0 until mutations.length()) {
                val choice = mutations.optJSONObject(i)
                    ?.optJSONObject("payload")
                    ?.optJSONObject("musicFormBooleanChoice")
                    ?: continue
                val id = choice.optString("id")
                val token = choice.optString("opaqueToken")
                if (id.isNotBlank() && token.isNotBlank()) {
                    choices[id] = token to choice.optBoolean("selected")
                }
            }
        }

        val countries = mutableListOf<ChartCountry>()
        var selectedCode = ""
        var selectedLabel = ""
        for (i in 0 until sections.length()) {
            val shelf = sections.optJSONObject(i)?.optJSONObject("musicShelfRenderer") ?: continue
            val filter = shelf.optJSONArray("subheaders")
                ?.optJSONObject(0)
                ?.optJSONObject("musicSideAlignedItemRenderer")
                ?.optJSONArray("startItems")
                ?.optJSONObject(0)
                ?.optJSONObject("musicSortFilterButtonRenderer")
                ?: continue
            selectedLabel = extractTextNode(filter.optJSONObject("title"))?.trim().orEmpty()
            val options = filter.optJSONObject("menu")
                ?.optJSONObject("musicMultiSelectMenuRenderer")
                ?.optJSONArray("options")
                ?: continue
            for (j in 0 until options.length()) {
                val option = options.optJSONObject(j)
                    ?.optJSONObject("musicMultiSelectMenuItemRenderer")
                    ?: continue
                val label = extractTextNode(option.optJSONObject("title"))?.trim().orEmpty()
                val key = option.optString("formItemEntityKey")
                val choice = choices[key] ?: continue
                if (label.isEmpty()) continue
                countries += ChartCountry(code = choice.first, label = label)
                if (choice.second) {
                    selectedCode = choice.first
                    selectedLabel = label
                }
            }
            break
        }

        val shelves = mutableListOf<ChartShelf>()
        for (i in 0 until sections.length()) {
            val carousel = sections.optJSONObject(i)?.optJSONObject("musicCarouselShelfRenderer") ?: continue
            val contents = carousel.optJSONArray("contents") ?: continue
            if (contents.length() == 0) continue
            val title = extractTextNode(
                carousel.optJSONObject("header")
                    ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                    ?.optJSONObject("title")
            )?.trim().orEmpty()
            val first = contents.optJSONObject(0) ?: continue
            val playlists = if (first.has("musicTwoRowItemRenderer")) {
                parseTwoRowPlaylists(contents)
            } else {
                emptyList()
            }
            val artists = if (playlists.isEmpty()) {
                parseCollectionsFromJsonTree(contents, CollectionSummary.Kind.ARTIST)
            } else {
                emptyList()
            }
            if (playlists.isNotEmpty() || artists.isNotEmpty()) {
                shelves += ChartShelf(
                    title = title,
                    playlists = playlists.distinctBy { it.browseId },
                    artists = artists.distinctBy { it.browseId }
                )
            }
        }

        return ChartsPage(
            selectedCountryCode = selectedCode,
            selectedCountryLabel = selectedLabel,
            countries = countries.distinctBy { it.code },
            shelves = shelves
        )
    }

    /** Reads the text suggestions from `music/get_search_suggestions`. */
    fun parseSearchSuggestions(node: Any?): List<String> {
        val out = LinkedHashSet<String>()
        collectSearchSuggestions(node, out)
        return out.toList()
    }

    private fun collectSearchSuggestions(node: Any?, out: MutableSet<String>) {
        when (node) {
            is JSONObject -> {
                val suggestion = node.optJSONObject("searchSuggestionRenderer")
                if (suggestion != null) {
                    val text = extractTextNode(suggestion.optJSONObject("suggestion"))?.trim().orEmpty()
                    if (text.isNotEmpty()) out.add(text)
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectSearchSuggestions(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectSearchSuggestions(node.opt(i), out)
                }
            }
        }
    }

    /** The `sectionListRenderer.contents` of a single-column browse page. */
    private fun browseSectionList(node: Any?): JSONArray? =
        (node as? JSONObject)
            ?.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")

    /** Walks a carousel for two-row cards that play a video. */
    private fun parseTwoRowSongs(node: Any?): List<Song> {
        val out = mutableListOf<Song>()
        collectTwoRowSongs(node, out)
        return out
    }

    private fun collectTwoRowSongs(node: Any?, out: MutableList<Song>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicTwoRowItemRenderer")) {
                    parseTwoRowSong(node.getJSONObject("musicTwoRowItemRenderer"))?.let { out.add(it) }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectTwoRowSongs(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectTwoRowSongs(node.opt(i), out)
                }
            }
        }
    }

    private fun parseTwoRowSong(item: JSONObject): Song? {
        val videoId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val title = extractTextNode(item.optJSONObject("title"))?.trim().orEmpty()
        if (title.isEmpty()) return null
        val subtitle = extractTextNode(item.optJSONObject("subtitle"))?.trim().orEmpty()
        val artist = subtitle.substringBefore(" • ").trim().ifBlank { "Unknown Artist" }
        val thumbs = item.optJSONObject("thumbnailRenderer")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        return Song(
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = pickThumbnailUrl(thumbs),
            durationSec = 0L,
            isExplicit = parseExplicitBadge(item)
        )
    }

    /** Walks a carousel for two-row `VL…` playlist cards. */
    private fun parseTwoRowPlaylists(node: Any?): List<PlaylistSummary> {
        val out = mutableListOf<PlaylistSummary>()
        collectTwoRowPlaylists(node, out)
        return out
    }

    private fun collectTwoRowPlaylists(node: Any?, out: MutableList<PlaylistSummary>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicTwoRowItemRenderer")) {
                    parseTwoRowPlaylist(node.getJSONObject("musicTwoRowItemRenderer"))?.let { out.add(it) }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectTwoRowPlaylists(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectTwoRowPlaylists(node.opt(i), out)
                }
            }
        }
    }

    private fun parseTwoRowPlaylist(item: JSONObject): PlaylistSummary? {
        val browseId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optString("browseId")
            .orEmpty()
        if (!browseId.startsWith("VL")) return null
        val title = extractTextNode(item.optJSONObject("title"))?.trim().orEmpty()
        if (title.isEmpty()) return null
        val subtitleRuns = item.optJSONObject("subtitle")?.optJSONArray("runs")
        val subtitle = buildString {
            if (subtitleRuns != null) {
                for (i in 0 until subtitleRuns.length()) {
                    append(subtitleRuns.optJSONObject(i)?.optString("text").orEmpty())
                }
            }
        }.trim()
        val author = subtitleRuns?.optJSONObject(0)?.optString("text")
            ?.takeIf { it.isNotBlank() }
            ?: "YouTube Music"
        val thumbs = item.optJSONObject("thumbnailRenderer")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        return PlaylistSummary(
            browseId = browseId,
            title = title,
            author = author,
            subtitle = subtitle,
            thumbnailUrl = pickThumbnailUrl(thumbs)
        )
    }

    /**
     * Reads a full artist browse page: header facts, the top-songs shelf, the
     * album, single, and similar-artist carousels, and the description shelf.
     *
     * Section titles arrive localized, so albums and singles are classified by
     * each card's own subtitle ("2026" vs "Single • 2026") and similar artists
     * by the `MUSIC_PAGE_TYPE_ARTIST` browse target. The songs shelf is the
     * only `musicShelfRenderer` on the page.
     */
    fun parseArtistBrowsePage(node: Any?, browseId: String): ArtistBrowsePage? {
        if (node !is JSONObject) return null
        val header = node.optJSONObject("header")
        val immersive = header?.optJSONObject("musicImmersiveHeaderRenderer")
        val visual = header?.optJSONObject("musicVisualHeaderRenderer")
        val name = extractTextNode(immersive?.optJSONObject("title"))
            ?: extractTextNode(visual?.optJSONObject("title"))
            ?: return null
        val headerThumb = immersive?.optJSONObject("thumbnail")
        val thumbnails = headerThumb
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?: visual?.optJSONObject("foregroundThumbnail")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
            ?: visual?.optJSONObject("thumbnail")
                ?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
        val monthlyListeners = extractTextNode(immersive?.optJSONObject("monthlyListenerCount"))
            ?.trim()
            .orEmpty()

        var description = extractTextNode(visual?.optJSONObject("description"))?.trim().orEmpty()
        var songsBrowseId: String? = null
        var songsParams: String? = null
        val topSongs = mutableListOf<Song>()
        val albums = mutableListOf<CollectionSummary>()
        val singles = mutableListOf<CollectionSummary>()
        val similar = mutableListOf<CollectionSummary>()

        val contents = node.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
            ?: return ArtistBrowsePage(
                browseId = browseId,
                name = name,
                subtitle = monthlyListeners,
                thumbnailUrl = pickThumbnailUrl(thumbnails),
                description = description,
                topSongs = emptyList(),
                albums = emptyList(),
                singles = emptyList(),
                similarArtists = emptyList(),
                songsBrowseId = null,
                songsParams = null
            )

        for (i in 0 until contents.length()) {
            val section = contents.optJSONObject(i) ?: continue
            val shelf = section.optJSONObject("musicShelfRenderer")
            if (shelf != null) {
                topSongs += parseSongsFromJsonTree(shelf.optJSONArray("contents"))
                    .distinctBy { it.videoId }
                val endpoint = shelf.optJSONObject("bottomEndpoint")
                    ?.optJSONObject("browseEndpoint")
                if (endpoint != null) {
                    songsBrowseId = endpoint.optString("browseId").takeIf { it.isNotBlank() }
                    songsParams = endpoint.optString("params").takeIf { it.isNotBlank() }
                }
                continue
            }
            val descriptionShelf = section.optJSONObject("musicDescriptionShelfRenderer")
            if (descriptionShelf != null && description.isBlank()) {
                description = extractTextNode(descriptionShelf.optJSONObject("description"))
                    ?.trim()
                    .orEmpty()
                continue
            }
            val carousel = section.optJSONObject("musicCarouselShelfRenderer") ?: continue
            val items = carousel.optJSONArray("contents") ?: continue
            val first = items.optJSONObject(0) ?: continue
            when {
                first.has("musicTwoRowItemRenderer") -> {
                    val row = first.getJSONObject("musicTwoRowItemRenderer")
                    val pageType = row.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?.optJSONObject("browseEndpointContextSupportedConfigs")
                        ?.optJSONObject("browseEndpointContextMusicConfig")
                        ?.optString("pageType")
                        .orEmpty()
                    when {
                        pageType == "MUSIC_PAGE_TYPE_ARTIST" ->
                            similar += parseCollectionsFromJsonTree(items, CollectionSummary.Kind.ARTIST)
                        pageType == "MUSIC_PAGE_TYPE_ALBUM" -> {
                            val subtitle = extractTextNode(row.optJSONObject("subtitle")).orEmpty()
                            val single = subtitle.startsWith("Single", ignoreCase = true) ||
                                subtitle.startsWith("EP", ignoreCase = true) ||
                                subtitle.startsWith("Singel", ignoreCase = true)
                            val target = if (single) singles else albums
                            target += parseCollectionsFromJsonTree(items, CollectionSummary.Kind.ALBUM)
                        }
                    }
                }
            }
        }

        return ArtistBrowsePage(
            browseId = browseId,
            name = name,
            subtitle = monthlyListeners,
            thumbnailUrl = pickThumbnailUrl(thumbnails),
            description = description,
            topSongs = topSongs.distinctBy { it.videoId },
            albums = albums.distinctBy { it.browseId },
            singles = singles.distinctBy { it.browseId },
            similarArtists = similar.distinctBy { it.browseId },
            songsBrowseId = songsBrowseId,
            songsParams = songsParams
        )
    }

    /**
     * Reads the popup credits dialog (`MPTC…` browse). Each section title is a
     * role ("Performed by") and its subtitle runs carry the people, separated
     * by newlines inside one run.
     */
    fun parseTrackCredits(node: Any?): List<SongCredit> {
        val dialog = findDismissableDialog(node) ?: return emptyList()
        val sections = dialog.optJSONArray("sections") ?: return emptyList()
        val credits = mutableListOf<SongCredit>()
        for (i in 0 until sections.length()) {
            val section = sections.optJSONObject(i)
                ?.optJSONObject("dismissableDialogContentSectionRenderer")
                ?: continue
            val role = extractTextNode(section.optJSONObject("title"))?.trim().orEmpty()
            val names = mutableListOf<String>()
            val runs = section.optJSONObject("subtitle")?.optJSONArray("runs")
            if (runs != null) {
                for (j in 0 until runs.length()) {
                    val text = runs.optJSONObject(j)?.optString("text").orEmpty()
                    text.split('\n').forEach { part ->
                        part.trim().takeIf { it.isNotEmpty() }?.let { names.add(it) }
                    }
                }
            }
            if (role.isNotEmpty() && names.isNotEmpty()) {
                credits.add(SongCredit(role, names))
            }
        }
        return credits
    }

    private fun findDismissableDialog(node: Any?): JSONObject? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("dismissableDialogRenderer")?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findDismissableDialog(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findDismissableDialog(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    /**
     * Reads the mood/genre buttons from `FEmusic_moods_and_genres`. Each button
     * carries the browse id and params needed to load its song feed.
     */
    fun parseMoodGenres(node: Any?): List<HomeChip> {
        val out = mutableListOf<HomeChip>()
        collectMoodGenres(node, out)
        return out
            .filter { it.label.isNotBlank() }
            .distinctBy { "${it.label}|${it.params.orEmpty()}" }
            .take(48)
    }

    private fun collectMoodGenres(node: Any?, out: MutableList<HomeChip>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicNavigationButtonRenderer")) {
                    val button = node.getJSONObject("musicNavigationButtonRenderer")
                    val label = button.optJSONObject("buttonText")
                        ?.optJSONArray("runs")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        ?.takeIf { it.isNotBlank() }
                    val endpoint = button.optJSONObject("clickCommand")
                        ?.optJSONObject("browseEndpoint")
                    val params = endpoint?.optString("params")?.takeIf { it.isNotBlank() }
                    val browseId = endpoint?.optString("browseId")?.takeIf { it.isNotBlank() }
                    if (label != null && (params != null || browseId != null)) {
                        out += HomeChip(
                            id = params ?: label,
                            label = label,
                            browseId = browseId,
                            params = params
                        )
                    }
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        collectMoodGenres(node.opt(keys.next()), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectMoodGenres(node.opt(i), out)
                }
            }
        }
    }

    /**
     * Reads a playlist page's song continuation. The first response keeps it
     * inside `musicPlaylistShelfRenderer`; later responses append items from
     * `appendContinuationItemsAction`. A short playlist can still expose a
     * section-level continuation for recommendations, which is not more songs,
     * so only these two containers are searched.
     */
    fun parsePlaylistContinuationToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicPlaylistShelfRenderer")?.let { shelf ->
                    parseContinuationToken(shelf)?.let { return it }
                }
                node.optJSONObject("appendContinuationItemsAction")?.let { appended ->
                    parseContinuationToken(appended)?.let { return it }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    parsePlaylistContinuationToken(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    parsePlaylistContinuationToken(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    /**
     * Reads the next radio page token (`nextRadioContinuationData`) from the
     * `next` response, both for the first page and continuation pages.
     */
    fun parseRadioContinuationToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("nextRadioContinuationData")?.let {
                    return it.optString("continuation").takeIf { token -> token.isNotBlank() }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    parseRadioContinuationToken(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    parseRadioContinuationToken(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    private fun parsePlaylistPanelItem(item: JSONObject): Song? {
        val videoId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val title = item.optJSONObject("title")
            ?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optString("text")
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val artist = item.optJSONObject("longBylineText")
            ?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optString("text")
            ?.takeIf { it.isNotBlank() }
            ?: "Unknown Artist"
        val thumbs = item.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val lengthText = item.optJSONObject("lengthText")
            ?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optString("text")
            .orEmpty()
        // The queue panel uses "3.33" (dot), not "3:33".
        return Song(
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = pickThumbnailUrl(thumbs),
            durationSec = Formatters.parseDurationSeconds(lengthText.replace('.', ':')),
            isExplicit = parseExplicitBadge(item)
        )
    }

    /**
     * Selects the best audio stream URL close to [targetBitrateBps] (default 128 kbps),
     * preferring the efficient Opus codec.
     */
    fun selectPreferredAudioUrl(playerJson: JSONObject, targetBitrateBps: Int = 128_000): String? {
        val streamingData = playerJson.optJSONObject("streamingData") ?: return null
        val formats = streamingData.optJSONArray("adaptiveFormats") ?: return null

        val candidates = mutableListOf<AudioCandidate>()
        for (i in 0 until formats.length()) {
            val fmt = formats.optJSONObject(i) ?: continue
            val mime = fmt.optString("mimeType", "")
            val url = fmt.optString("url", "")
            if (mime.startsWith("audio/") && url.isNotBlank()) {
                val bitrate = fmt.optInt("bitrate", 0)
                candidates += AudioCandidate(url, bitrate, mime.contains("opus", ignoreCase = true))
            }
        }

        if (candidates.isEmpty()) return null

        val upperBound = (targetBitrateBps + 20_000).coerceAtLeast(80_000)
        return candidates
            .filter { it.bitrate in 40_000..upperBound }
            .sortedWith(
                compareBy<AudioCandidate> { abs(it.bitrate - targetBitrateBps) }
                    .thenByDescending { it.isOpus }
            )
            .firstOrNull()?.url
            ?: candidates.minByOrNull { abs(it.bitrate - targetBitrateBps) }?.url
    }

    private val thumbSizeRegex = Regex("=w(\\d+)-h\\d+")

    /**
     * Selects the smallest thumbnail that is still ≥ [targetPx] (default 120 px) so
     * list rows stay sharp on 720p screens without downloading a 544 px image per row.
     * If none qualifies, the largest available thumbnail is used.
     */
    private fun pickThumbnailUrl(thumbs: JSONArray?, targetPx: Int = 120): String {
        if (thumbs == null) return ""
        var bestUrl = ""
        var bestSize = Int.MAX_VALUE
        var largestUrl = ""
        var largestSize = -1
        for (i in 0 until thumbs.length()) {
            val url = thumbs.optJSONObject(i)?.optString("url").orEmpty()
            if (url.isBlank()) continue
            val size = thumbSizeRegex.find(url)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (size > largestSize) {
                largestSize = size
                largestUrl = url
            }
            if (size >= targetPx && size < bestSize) {
                bestSize = size
                bestUrl = url
            }
        }
        return bestUrl.ifBlank { largestUrl }
    }

    private fun parseListItem(item: JSONObject): Song? {
        val videoId = item.optJSONObject("playlistItemData")?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: item.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.isNotBlank() }
            ?: return null

        val flexCols = item.optJSONArray("flexColumns") ?: return null
        val title = extractRunsText(flexCols.optJSONObject(0)) ?: return null
        val subtitleRuns = flexCols.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")

        var artist = "Unknown Artist"
        var durationSec = 0L
        if (subtitleRuns != null && subtitleRuns.length() > 0) {
            artist = subtitleRuns.optJSONObject(0)?.optString("text") ?: artist
            for (i in 0 until subtitleRuns.length()) {
                val txt = subtitleRuns.optJSONObject(i)?.optString("text") ?: ""
                if (txt.contains(":")) {
                    durationSec = Formatters.parseDurationSeconds(txt)
                }
            }
        }
        if (durationSec == 0L) {
            // Playlist shelves carry the duration in the fixed column as "3.31".
            val fixedLength = item.optJSONArray("fixedColumns")
                ?.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
                ?.optJSONObject("text")
                ?.optJSONArray("runs")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
            if (fixedLength.isNotBlank()) {
                durationSec = Formatters.parseDurationSeconds(fixedLength.replace('.', ':'))
            }
        }

        val thumbs = item.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val thumbUrl = pickThumbnailUrl(thumbs)

        return Song(
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = thumbUrl,
            durationSec = durationSec,
            creditsBrowseId = parseCreditsBrowseId(item),
            isExplicit = parseExplicitBadge(item)
        )
    }

    /**
     * YouTube Music rows carry their explicit mark in the `badges` or
     * `subtitleBadges` arrays as a `musicInlineBadgeRenderer` whose icon type
     * is `MUSIC_EXPLICIT_BADGE`. No badge means the track is clean, or that
     * the shelf did not include one.
     */
    private fun parseExplicitBadge(item: JSONObject): Boolean =
        hasExplicitBadge(item.optJSONArray("badges")) ||
            hasExplicitBadge(item.optJSONArray("subtitleBadges"))

    private fun hasExplicitBadge(array: JSONArray?): Boolean {
        if (array == null) return false
        for (index in 0 until array.length()) {
            val iconType = array.optJSONObject(index)
                ?.optJSONObject("musicInlineBadgeRenderer")
                ?.optJSONObject("icon")
                ?.optString("iconType")
            if (iconType == "MUSIC_EXPLICIT_BADGE") return true
        }
        return false
    }

    /**
     * Reads the row's "View song credits" menu target. The credits id starts
     * with `MPTC`; for some tracks it equals the video id, for others it is an
     * unrelated opaque token.
     */
    private fun parseCreditsBrowseId(item: JSONObject): String? {
        val items = item.optJSONObject("menu")
            ?.optJSONObject("menuRenderer")
            ?.optJSONArray("items")
            ?: return null
        for (i in 0 until items.length()) {
            val browse = items.optJSONObject(i)
                ?.optJSONObject("menuNavigationItemRenderer")
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?: continue
            val id = browse.optString("browseId")
            if (id.startsWith("MPTC")) return id
        }
        return null
    }

    private fun extractRunsText(colObj: JSONObject?): String? {
        val runs = colObj
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs") ?: return null
        return runs.optJSONObject(0)?.optString("text")?.takeIf { it.isNotBlank() }
    }
}
