package me.yoganata.zyn.data.local

import android.content.Context
import me.yoganata.zyn.data.model.Song
import me.yoganata.zyn.player.QueueOps
import me.yoganata.zyn.player.QueueOrigin
import me.yoganata.zyn.player.RepeatOption
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Playback queue snapshot persisted so playback can resume after the app
 * process is killed.
 *
 * Version 2 adds [origins] and [sourceLabel] so Up Next/Radio grouping and the
 * "Played from" label remain correct after restore. Version 3 adds
 * [historyIds] and [shuffleBaseIds] so Previous, the History section, and the
 * shuffle order survive process death. Version 4 adds [sourceKey] so a playlist
 * Play button still toggles the restored queue.
 */
data class QueueSnapshot(
    val songs: List<Song>,
    val origins: List<QueueOrigin>,
    val currentIndex: Int,
    val positionMs: Long,
    val repeatOption: RepeatOption,
    val shuffleEnabled: Boolean,
    val sourceLabel: String?,
    val savedAt: Long,
    val historyIds: List<String> = emptyList(),
    val shuffleBaseIds: List<String> = emptyList(),
    val sourceKey: String? = null
)

/**
 * Queue snapshot storage at `filesDir/queue.json`.
 *
 * Writes use a temporary file followed by `renameTo` so the old snapshot is not
 * corrupted if the process dies while saving. The caller (see `MainViewModel`)
 * bounds the snapshot so the file stays small.
 */
class QueueStore(context: Context) {

    private val file = File(context.filesDir, FILE_NAME)

    /** Reads the last snapshot, or `null` when absent or corrupt. */
    fun load(): QueueSnapshot? {
        if (!file.exists()) return null
        return runCatching { QueueSnapshotCodec.decode(file.readText()) }.getOrNull()
    }

    /** Writes the snapshot atomically; a save failure never stops playback. */
    fun save(snapshot: QueueSnapshot) {
        runCatching {
            val payload = QueueSnapshotCodec.encode(snapshot)
            val temp = File(file.parentFile, "$FILE_NAME.tmp")
            temp.writeText(payload)
            if (!temp.renameTo(file)) {
                file.writeText(payload)
                temp.delete()
            }
        }
    }

    /** Deletes the snapshot, for example when the user clears the queue. */
    fun clear() {
        runCatching { file.delete() }
    }

    private companion object {
        const val FILE_NAME = "queue.json"
    }
}

/**
 * Pure JSON codec for [QueueSnapshot], separate from [QueueStore] so it can be
 * tested without an Android `Context`.
 */
internal object QueueSnapshotCodec {

    private const val VERSION = 4

    fun encode(snapshot: QueueSnapshot): String = JSONObject().apply {
        put("version", VERSION)
        put("songs", SongJson.toJsonArray(snapshot.songs))
        put(
            "origins",
            JSONArray().apply {
                snapshot.origins.forEach { put(it.name) }
            }
        )
        put("currentIndex", snapshot.currentIndex)
        put("positionMs", snapshot.positionMs)
        put("repeat", snapshot.repeatOption.name)
        put("shuffle", snapshot.shuffleEnabled)
        snapshot.sourceLabel?.let { put("sourceLabel", it) }
        snapshot.sourceKey?.let { put("sourceKey", it) }
        put(
            "historyIds",
            JSONArray().apply {
                snapshot.historyIds.forEach { put(it) }
            }
        )
        put(
            "shuffleBaseIds",
            JSONArray().apply {
                snapshot.shuffleBaseIds.forEach { put(it) }
            }
        )
        put("savedAt", snapshot.savedAt)
    }.toString()

    fun decode(payload: String): QueueSnapshot? = runCatching {
        val json = JSONObject(payload)
        val version = json.optInt("version", 0)
        if (version !in 1..VERSION) return null
        val songs = SongJson.listFromJson(json.optJSONArray("songs"))
        if (songs.isEmpty()) return null

        val origins = if (version >= 2) {
            val array = json.optJSONArray("origins")
            val parsed = ArrayList<QueueOrigin>(songs.size)
            if (array != null) {
                for (index in 0 until array.length()) {
                    val origin = runCatching {
                        QueueOrigin.valueOf(array.optString(index))
                    }.getOrDefault(QueueOrigin.USER)
                    parsed.add(origin)
                }
            }
            QueueOps.normalizeOrigins(songs.size, parsed)
        } else {
            List(songs.size) { QueueOrigin.USER }
        }

        val knownIds = songs.mapTo(HashSet()) { it.videoId }
        val historyIds = if (version >= 3) {
            val array = json.optJSONArray("historyIds")
            if (array == null) {
                emptyList()
            } else {
                buildList {
                    for (index in 0 until array.length()) {
                        val id = array.optString(index)
                        if (id.isNotBlank() && id in knownIds) add(id)
                    }
                }
            }
        } else {
            emptyList()
        }
        val shuffleBaseIds = if (version >= 3) {
            val array = json.optJSONArray("shuffleBaseIds")
            if (array == null) {
                emptyList()
            } else {
                buildList {
                    for (index in 0 until array.length()) {
                        val id = array.optString(index)
                        if (id.isNotBlank() && id in knownIds) add(id)
                    }
                }
            }
        } else {
            emptyList()
        }

        QueueSnapshot(
            songs = songs,
            origins = origins,
            currentIndex = json.optInt("currentIndex", 0).coerceIn(0, songs.lastIndex),
            positionMs = json.optLong("positionMs", 0L).coerceAtLeast(0L),
            repeatOption = runCatching {
                RepeatOption.valueOf(json.optString("repeat", RepeatOption.OFF.name))
            }.getOrDefault(RepeatOption.OFF),
            shuffleEnabled = json.optBoolean("shuffle", false),
            sourceLabel = json.optString("sourceLabel").takeIf { it.isNotBlank() },
            savedAt = json.optLong("savedAt", 0L),
            historyIds = historyIds,
            shuffleBaseIds = shuffleBaseIds,
            sourceKey = if (version >= 4) {
                json.optString("sourceKey").takeIf { it.isNotBlank() }
            } else {
                null
            }
        )
    }.getOrNull()
}
