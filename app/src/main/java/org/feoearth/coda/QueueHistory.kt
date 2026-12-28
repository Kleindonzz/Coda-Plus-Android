// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import android.content.SharedPreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** One played song and the playlist it was played from, so the queue's
 * history section can switch back to that playlist later, even after other
 * playlists have been played in between. [source] is the source playlist id
 * carried by the queue slot (0 for ad-hoc plays with no playlist behind
 * them: search, album, local, downloads, radio). */
internal data class QueueHistoryEntry(
    val track: Track,
    val source: Long = 0,
    val playedAt: Long = 0,
) {
    /** Same song from the same playlist is one history row; the same song
     * played from a different playlist is a row of its own. */
    val identity: String get() = "${track.id}|$source"
}

internal const val QUEUE_HISTORY_LIMIT = 500
internal const val QUEUE_HISTORY_DISPLAY_LIMIT = 100

/** Newest first. Replaying a song from the same playlist moves its row to
 * the front instead of duplicating it. */
internal fun insertQueueHistory(
    entries: List<QueueHistoryEntry>,
    entry: QueueHistoryEntry,
    limit: Int = QUEUE_HISTORY_LIMIT,
): List<QueueHistoryEntry> =
    (listOf(entry) + entries.filter { it.identity != entry.identity }).take(limit)

/** Rows for the queue's history section: oldest first so the most recent
 * play sits just above the current song. The current song's own latest
 * entry is left out — it is the row below the history. */
internal fun queueHistoryDisplay(
    entries: List<QueueHistoryEntry>,
    currentTrackId: String?,
    limit: Int = QUEUE_HISTORY_DISPLAY_LIMIT,
): List<QueueHistoryEntry> {
    val rest = entries.toMutableList()
    val own = rest.indexOfFirst { it.track.id == currentTrackId }
    if (own >= 0) rest.removeAt(own)
    return rest.take(limit).reversed()
}

internal sealed interface PreviousStep {
    data class Entry(val entry: QueueHistoryEntry) : PreviousStep

    /** No (more) history to walk: fall back to the queue's previous slot.
     * [wrap] allows the repeat-all wrap to the queue tail; it is off once a
     * history walk is exhausted so previous never jumps to the playlist end. */
    data class QueueFallback(val wrap: Boolean) : PreviousStep
}

/** Walks back through the playback history one previous-press at a time.
 * Playing a history entry re-records it at the head of the history, so the
 * remaining entries are snapshotted here instead of re-reading the head —
 * otherwise previous would ping-pong between the last two songs. */
internal class QueueHistoryWalk {
    private var remaining: List<QueueHistoryEntry> = emptyList()
    private var expectedTrackId: String? = null
    private var inFlightTrackId: String? = null

    fun reset() {
        remaining = emptyList()
        expectedTrackId = null
        inFlightTrackId = null
    }

    /** A history row was tapped: previous should keep walking back from
     * the entries older than it. */
    fun startAt(entry: QueueHistoryEntry, entries: List<QueueHistoryEntry>) {
        val index = entries.indexOfFirst { it.identity == entry.identity }
        remaining = if (index >= 0) entries.drop(index + 1) else entries
        expectedTrackId = entry.track.id
        inFlightTrackId = entry.track.id
    }

    fun next(currentTrackId: String, entries: List<QueueHistoryEntry>): PreviousStep {
        if (inFlightTrackId == currentTrackId) inFlightTrackId = null
        if (expectedTrackId == currentTrackId || inFlightTrackId != null) {
            // The song the walk last landed (or is still landing) on.
            val landing = expectedTrackId ?: currentTrackId
            while (remaining.isNotEmpty()) {
                val entry = remaining.first()
                remaining = remaining.drop(1)
                // The same song from another playlist is not a step back.
                if (entry.track.id == landing) continue
                expectedTrackId = entry.track.id
                inFlightTrackId = entry.track.id
                return PreviousStep.Entry(entry)
            }
            reset()
            return PreviousStep.QueueFallback(wrap = false)
        }
        // Fresh walk. Drop the current song's own entries at the head; when
        // it has not been recorded yet the head is already the previous song.
        var rest = entries
        while (rest.firstOrNull()?.track?.id == currentTrackId) rest = rest.drop(1)
        val entry = rest.firstOrNull() ?: return PreviousStep.QueueFallback(wrap = true)
        remaining = rest.drop(1)
        expectedTrackId = entry.track.id
        inFlightTrackId = entry.track.id
        return PreviousStep.Entry(entry)
    }
}

internal fun encodeQueueHistory(entries: List<QueueHistoryEntry>): String {
    val array = JSONArray()
    for (entry in entries) {
        array.put(JSONObject()
            .put("track", entry.track.toJson())
            .put("source", entry.source)
            .put("playedAt", entry.playedAt))
    }
    return array.toString()
}

internal fun decodeQueueHistory(raw: String?): List<QueueHistoryEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
    val entries = ArrayList<QueueHistoryEntry>(array.length())
    for (index in 0 until array.length()) {
        val row = array.optJSONObject(index) ?: continue
        val track = row.optJSONObject("track")?.let {
            runCatching { Track.fromJson(it) }.getOrNull()
        } ?: continue
        entries.add(QueueHistoryEntry(track, row.optLong("source"), row.optLong("playedAt")))
    }
    // One row per song+playlist, newest first, however the file was written.
    val seen = HashSet<String>()
    return entries.filter { seen.add(it.identity) }.take(QUEUE_HISTORY_LIMIT)
}

/** Seed from the plain track history recorded before sources were kept:
 * those entries show in the queue and previous can walk them, they just
 * have no playlist to switch back to. Newest first, like the source. */
internal fun seedQueueHistory(raw: String?): List<QueueHistoryEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
    val entries = ArrayList<QueueHistoryEntry>(array.length())
    for (index in 0 until array.length()) {
        val track = array.optJSONObject(index)?.let {
            runCatching { Track.fromJson(it) }.getOrNull()
        } ?: continue
        entries.add(QueueHistoryEntry(track, source = 0, playedAt = (array.length() - index).toLong()))
    }
    val seen = HashSet<String>()
    return entries.filter { seen.add(it.identity) }.take(QUEUE_HISTORY_LIMIT)
}

/** Cross-playlist playback history, persisted next to the plain track
 * history (which keeps its existing wire format for its other consumers).
 * The playback service records; the UI observes [entries]. Same process,
 * so one in-memory flow serves both. */
internal object QueueHistory {
    private const val KEY = "queue-history-v1"

    private sealed interface Op {
        data class Record(val entry: QueueHistoryEntry) : Op
        data class Remove(val identity: String) : Op
        data object Clear : Op
    }

    private val lock = Any()
    private val writer = CoroutineScope(Dispatchers.IO.limitedParallelism(1))
    private val loadedSignal = CompletableDeferred<Unit>()
    private var preferences: SharedPreferences? = null
    private var loaded = false
    private val pending = ArrayList<Op>()

    private val mutableEntries = MutableStateFlow<List<QueueHistoryEntry>>(emptyList())
    val entries: StateFlow<List<QueueHistoryEntry>> = mutableEntries.asStateFlow()

    val isLoaded: Boolean get() = synchronized(lock) { loaded }

    fun init(preferences: SharedPreferences) {
        synchronized(lock) {
            if (this.preferences != null) return
            this.preferences = preferences
        }
        writer.launch {
            val raw = preferences.getString(KEY, null)
            val saved = if (raw == null) seedQueueHistory(preferences.getString(Library.HISTORY, null))
                else decodeQueueHistory(raw)
            synchronized(lock) {
                var result = saved
                for (op in pending) result = apply(result, op)
                val changed = pending.isNotEmpty() || raw == null && result.isNotEmpty()
                pending.clear()
                loaded = true
                mutableEntries.value = result
                if (changed) saveLocked(result)
            }
            loadedSignal.complete(Unit)
        }
    }

    suspend fun awaitLoaded() = loadedSignal.await()

    fun record(track: Track, source: Long) {
        val entry = QueueHistoryEntry(track, source, System.currentTimeMillis())
        mutate(Op.Record(entry))
    }

    fun remove(entry: QueueHistoryEntry) = mutate(Op.Remove(entry.identity))

    fun clear() = mutate(Op.Clear)

    private fun mutate(op: Op) {
        synchronized(lock) {
            if (!loaded) {
                pending.add(op)
                return
            }
            val next = apply(mutableEntries.value, op)
            if (next != mutableEntries.value) {
                mutableEntries.value = next
                saveLocked(next)
            }
        }
    }

    private fun apply(entries: List<QueueHistoryEntry>, op: Op): List<QueueHistoryEntry> = when (op) {
        is Op.Record -> insertQueueHistory(entries, op.entry)
        is Op.Remove -> entries.filter { it.identity != op.identity }
        Op.Clear -> emptyList()
    }

    /** Called with [lock] held; encoding and the write run on the writer. */
    private fun saveLocked(entries: List<QueueHistoryEntry>) {
        val prefs = preferences ?: return
        writer.launch {
            prefs.edit().putString(KEY, encodeQueueHistory(entries)).apply()
        }
    }
}
