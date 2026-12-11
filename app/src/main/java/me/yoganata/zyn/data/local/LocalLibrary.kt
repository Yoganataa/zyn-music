package me.yoganata.zyn.data.local

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.ui.UiMessage

/**
 * Owns the device-local audio library: the files imported through the system
 * picker plus the tracks MediaStore reports on the device.
 *
 * Imports are persisted as a small JSON file in `filesDir` so their URIs and
 * metadata survive process death without a Room table. The MediaStore scan
 * stays separate from YouTube rows: local tracks never enter favorites,
 * history, or stats unless the user plays them from the local section, and
 * then they play by content URI only.
 */
class LocalLibrary(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onStatus: (UiMessage) -> Unit
) {

    /** Files picked by the user, newest import first. */
    private val _imported = MutableStateFlow<List<Song>>(emptyList())
    val imported: StateFlow<List<Song>> = _imported.asStateFlow()

    /** MediaStore audio on the device; empty until the user grants access. */
    private val _deviceSongs = MutableStateFlow<List<Song>>(emptyList())
    val deviceSongs: StateFlow<List<Song>> = _deviceSongs.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    init {
        scope.launch {
            _imported.value = withContext(Dispatchers.IO) { loadImports() }
        }
    }

    /** Remembers picked files and loads their regular metadata rows too. */
    fun addImported(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val grants = uris.mapNotNull { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    uri
                }.getOrNull()
            }
            val rows = withContext(Dispatchers.IO) {
                grants.mapNotNull { uri -> readTrackMetadata(uri) }
            }
            val merged = (rows + _imported.value).distinctBy { it.videoId }
            _imported.value = merged
            withContext(Dispatchers.IO) { saveImports(merged) }
            onStatus(
                UiMessage(
                    me.yoganata.zyn.R.string.local_import_done,
                    listOf(rows.size)
                )
            )
        }
    }

    /** Drops one imported file. MediaStore tracks are not stored, so they stay. */
    fun removeImported(song: Song) {
        val remaining = _imported.value.filterNot { it.videoId == song.videoId }
        _imported.value = remaining
        scope.launch { withContext(Dispatchers.IO) { saveImports(remaining) } }
    }

    /**
     * Queries MediaStore for audio. Safe to call repeatedly; dedupes by URI.
     * The broad catch is deliberate: a provider failure shows the empty state
     * plus a status instead of crashing the Collection tab.
     */
    @Suppress("TooGenericExceptionCaught")
    fun scanDeviceLibrary() {
        if (_isScanning.value) return
        _isScanning.value = true
        scope.launch {
            try {
                val songs = withContext(Dispatchers.IO) { queryDeviceAudio() }
                _deviceSongs.value = songs
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w(TAG, "Local library scan failed", e)
                _deviceSongs.value = emptyList()
                onStatus(UiMessage(me.yoganata.zyn.R.string.local_scan_failed))
            } finally {
                _isScanning.value = false
            }
        }
    }

    /** Every local track the section can play: imports first, then device files. */
    fun allLocalSongs(): List<Song> =
        (_imported.value + _deviceSongs.value).distinctBy { it.videoId }

    private fun queryDeviceAudio(): List<Song> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA
        )
        val result = ArrayList<Song>()
        val seen = HashSet<String>()
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0",
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIndex)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val uriText = uri.toString()
                    if (!seen.add(uriText)) continue
                    val title = cursor.getString(titleIndex)?.trim().orEmpty()
                    if (title.isBlank()) continue
                    val artist = cursor.getString(artistIndex)?.trim()
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: cursor.getString(albumIndex)?.trim()?.takeIf { it.isNotBlank() }
                        ?: "Unknown Artist"
                    val path = cursor.getString(dataIndex).orEmpty()
                    result.add(
                        Song(
                            videoId = uriText,
                            title = title,
                            artist = artist,
                            thumbnailUrl = "",
                            durationSec = (cursor.getLong(durationIndex) / 1000L).coerceAtLeast(0L),
                            localUri = uriText
                        )
                    )
                }
            }
        }
        return result
    }

    private fun readTrackMetadata(uri: Uri): Song? {
        val resolver = context.contentResolver
        val projection = arrayOf(
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )
        val fallbackTitle = uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
        var title = fallbackTitle
        var artist = "Unknown Artist"
        var durationSec = 0L
        runCatching {
            resolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val titleIndex = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                    val artistIndex = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                    val durationIndex = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                    if (titleIndex >= 0) {
                        cursor.getString(titleIndex)?.trim()?.takeIf { it.isNotBlank() }
                            ?.let { title = it }
                    }
                    if (artistIndex >= 0) {
                        cursor.getString(artistIndex)?.trim()
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                            ?.let { artist = it }
                    }
                    if (durationIndex >= 0) {
                        durationSec = (cursor.getLong(durationIndex) / 1000L).coerceAtLeast(0L)
                    }
                }
            }
        }
        return Song(
            videoId = uri.toString(),
            title = title,
            artist = artist,
            thumbnailUrl = "",
            durationSec = durationSec,
            localUri = uri.toString()
        )
    }

    private fun loadImports(): List<Song> = runCatching {
        val file = importsFile()
        if (!file.exists()) return@runCatching emptyList()
        val root = org.json.JSONObject(file.readText())
        val array = root.optJSONArray("songs") ?: return@runCatching emptyList()
        SongJson.listFromJson(array).filter { !it.localUri.isNullOrBlank() }
    }.getOrDefault(emptyList())

    private fun saveImports(songs: List<Song>) {
        runCatching {
            val file = importsFile()
            val payload = org.json.JSONObject().apply {
                put("songs", SongJson.toJsonArray(songs))
            }
            val temp = java.io.File(file.parentFile, "local_library.json.tmp")
            temp.writeText(payload.toString())
            if (!temp.renameTo(file)) {
                file.writeText(payload.toString())
                temp.delete()
            }
        }
    }

    private fun importsFile(): java.io.File =
        java.io.File(context.filesDir, "local_library.json")

    private companion object {
        const val TAG = "Zyn"
    }
}
