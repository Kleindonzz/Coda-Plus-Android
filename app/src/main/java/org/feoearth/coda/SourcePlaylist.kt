// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/** Opens the local 最近播放 page; provided by the phone shell, which owns navigation. */
internal val LocalOpenRecents = compositionLocalOf<(() -> Unit)?> { null }

/** One account playlist considered as a possible source of the playing queue.
 * [trackIds] is null while its contents have not been loaded yet. */
internal data class SourcePlaylistCandidate(
    val entry: CatalogEntry,
    val trackIds: List<String>?,
    val editable: Boolean,
)

/**
 * Where 「前往来源歌单」 leads and whether 「从当前歌单删除」 may be offered.
 * [destination] is a playlist detail page; [recents] is the 最近播放 fallback
 * used when no playlist can be identified. [removable] is only ever a
 * self-created editable playlist, never a recommended or collected one.
 */
internal data class SourceMenuState(
    val destination: CatalogEntry? = null,
    val recents: Boolean = false,
    val removable: CatalogEntry? = null,
) {
    val hasDestination: Boolean get() = destination != null || recents
}

/**
 * Resolves the source playlist of the current track in layers, mirroring the
 * iOS player menu: the source recorded on the queue slot first, then
 * inference from the queue itself for queues persisted by older builds (or
 * entry points that never recorded one), and finally 最近播放 — a list that
 * always contains the playing song — so the entry never disappears for the
 * current track. Deletion is stricter: only a playlist known to be editable
 * and unambiguously the source (or the sole editable playlist holding the
 * song, for a queue with no recorded source) is offered.
 */
internal fun resolveSourceMenuState(
    trackId: String,
    provider: MusicProvider?,
    recordedSourceId: Long,
    queueTrackIds: List<String>,
    candidates: List<SourcePlaylistCandidate>,
): SourceMenuState {
    val playlists = candidates.filter {
        it.entry.kind == CatalogKind.Playlists && !it.entry.isChart && !it.entry.isRadio
    }.distinctBy { Triple(it.entry.provider, it.entry.id, it.entry.remoteKey) }
    if (recordedSourceId != 0L) {
        // The recorded id belongs to the playlist the queue came from; after a
        // cross-platform version switch the track's own provider may differ,
        // so a known account playlist with that id still wins over synthesis.
        val known = playlists.firstOrNull { it.entry.id == recordedSourceId && it.entry.provider == provider }
            ?: playlists.firstOrNull { it.entry.id == recordedSourceId }
        val destination = known?.entry ?: provider?.let {
            CatalogEntry(recordedSourceId, "", "", null, CatalogKind.Playlists, it)
        }
        if (destination != null) return SourceMenuState(
            destination = destination,
            removable = known?.takeIf(SourcePlaylistCandidate::editable)?.entry,
        )
    }
    bestQueueMatch(trackId, queueTrackIds, playlists)?.let { match ->
        return SourceMenuState(
            destination = match.entry,
            removable = match.takeIf(SourcePlaylistCandidate::editable)?.entry,
        )
    }
    return SourceMenuState(recents = true, removable = uniqueEditableHolder(trackId, playlists))
}

/** Best unique playlist whose songs substantially overlap the queue. A
 * single-song queue matches only when exactly one playlist holds it. */
private fun bestQueueMatch(
    trackId: String,
    queueTrackIds: List<String>,
    playlists: List<SourcePlaylistCandidate>,
): SourcePlaylistCandidate? {
    if (queueTrackIds.isEmpty() || trackId !in queueTrackIds) return null
    val queueSet = queueTrackIds.toSet()
    val holders = playlists.filter { it.trackIds?.contains(trackId) == true }
    var best: SourcePlaylistCandidate? = null
    var bestScore = Int.MIN_VALUE
    var tied = false
    for (candidate in holders) {
        val ids = candidate.trackIds ?: continue
        val overlap = queueSet.intersect(ids.toSet()).size
        val exact = ids == queueTrackIds
        val substantial = if (queueTrackIds.size == 1) holders.size == 1
            else overlap >= 2 && overlap >= 0.8 * minOf(queueTrackIds.size, ids.size)
        if (!exact && !substantial) continue
        val score = overlap * 2 + (if (exact) 100_000 else 0) - kotlin.math.abs(ids.size - queueTrackIds.size)
        when {
            score > bestScore -> { best = candidate; bestScore = score; tied = false }
            score == bestScore -> tied = true
        }
    }
    return if (tied) null else best
}

/** For a queue with no recorded source: the one editable playlist holding
 * the song, when there is exactly one. Several holders are ambiguous —
 * deleting from a guessed one would be wrong. */
private fun uniqueEditableHolder(
    trackId: String,
    playlists: List<SourcePlaylistCandidate>,
): CatalogEntry? = playlists
    .filter { it.editable && it.trackIds?.contains(trackId) == true }
    .singleOrNull()?.entry

/**
 * Live source state for [track]; empty unless it is the playing track, since
 * only the playing song has a source playlist. The recorded source lives on
 * the current queue slot ([QueueSlot.source], 0 when none was recorded).
 */
@Composable
internal fun rememberSourceMenuState(model: CodaModel, track: Track): SourceMenuState {
    val queue by model.queueControls.state.collectAsState()
    val isCurrent = model.current?.id == track.id
    val entries = if (isCurrent) model.musicAccounts.providers.flatMap { model.accountPlaylists(it) }
        else emptyList()
    // Reading each loaded size keeps this composition subscribed to collection
    // loads, so inference sharpens once a playlist's contents arrive.
    val loadedSizes = entries.map { model.collectionContent(it).tracks.size }
    return remember(queue, track.id, isCurrent, entries, loadedSizes) {
        if (!isCurrent) return@remember SourceMenuState()
        val slot = queue.slots.getOrNull(queue.currentIndex)?.takeIf { it.track.id == track.id }
        val queueIds = if (queue.slots.any { it.track.id == track.id }) queue.slots.map { it.track.id }
            else emptyList()
        val candidates = entries.map { entry ->
            val content = model.collectionContent(entry)
            SourcePlaylistCandidate(
                entry = entry,
                trackIds = if (content.loading && content.tracks.isEmpty()) null
                    else content.tracks.map(Track::id),
                editable = model.canEditPlaylist(entry) &&
                    entry.provider.scriptPlatform()?.has("mutations@1", "updatePlaylistTracks") != false,
            )
        }
        resolveSourceMenuState(track.id, track.libraryProvider, slot?.source ?: 0L, queueIds, candidates)
    }
}

/** 「前往来源歌单」; rendered only when a destination handler exists. */
@Composable
internal fun SourcePlaylistMenuItem(
    state: SourceMenuState,
    openDestination: ((CatalogEntry) -> Unit)?,
    dismiss: () -> Unit,
) {
    val openRecents = LocalOpenRecents.current
    val destination = state.destination
    when {
        destination != null && openDestination != null -> CodaMenuItem(
            "前往来源歌单", icon = PlayerIcons.TrackList,
            subtitle = destination.title.takeIf(String::isNotBlank),
        ) {
            dismiss()
            openDestination(destination)
        }
        state.recents && openRecents != null -> CodaMenuItem(
            "前往来源歌单", icon = PlayerIcons.TrackList, subtitle = "最近播放",
        ) {
            dismiss()
            openRecents()
        }
    }
}

/** Whether [SourcePlaylistMenuItem] will render; callers use it for dividers. */
@Composable
internal fun sourcePlaylistItemVisible(state: SourceMenuState, openDestination: ((CatalogEntry) -> Unit)?): Boolean =
    state.destination != null && openDestination != null || state.recents && LocalOpenRecents.current != null

/** 「从当前歌单删除」; only for a self-created editable source playlist. The
 * library layer reports success or failure itself. */
@Composable
internal fun RemoveFromSourcePlaylistMenuItem(
    model: CodaModel,
    track: Track,
    state: SourceMenuState,
    dismiss: () -> Unit,
) {
    val removable = state.removable ?: return
    CodaMenuItem("从当前歌单删除", icon = Icons.Default.Delete, destructive = true) {
        dismiss()
        model.changeCloudPlaylist(removable, track, add = false)
    }
}
