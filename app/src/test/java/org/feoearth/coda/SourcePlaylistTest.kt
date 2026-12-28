// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourcePlaylistTest {
    private val netease = MusicProvider.Netease
    private val qq = MusicProvider.QQ

    private fun candidate(
        id: Long,
        provider: MusicProvider = netease,
        tracks: List<String>? = null,
        editable: Boolean = false,
        liked: Boolean = false,
    ) = SourcePlaylistCandidate(
        CatalogEntry(id, "歌单$id", "", null, CatalogKind.Playlists, provider, owned = editable, likedList = liked),
        tracks, editable,
    )

    private fun resolve(
        recorded: Long = 0,
        queue: List<String> = listOf("a", "b", "c"),
        candidates: List<SourcePlaylistCandidate> = emptyList(),
        provider: MusicProvider? = netease,
    ) = resolveSourceMenuState("a", provider, recorded, queue, candidates)

    @Test fun recordedEditablePlaylistIsDestinationAndRemovable() {
        val mine = candidate(7, editable = true)
        val state = resolve(recorded = 7, candidates = listOf(mine))
        assertEquals(7L, state.destination?.id)
        assertEquals(7L, state.removable?.id)
        assertFalse(state.recents)
    }

    @Test fun recordedCollectedOrRecommendedPlaylistIsNotRemovable() {
        val collected = candidate(7, editable = false)
        val state = resolve(recorded = 7, candidates = listOf(collected))
        assertEquals(7L, state.destination?.id)
        assertNull(state.removable)
    }

    @Test fun recordedUnknownPlaylistSynthesizesDestinationWithoutDelete() {
        val state = resolve(recorded = 42)
        assertEquals(42L, state.destination?.id)
        assertEquals(netease, state.destination?.provider)
        assertNull(state.removable)
    }

    @Test fun recordedIdPrefersTrackProviderOverSameIdElsewhere() {
        val other = candidate(7, provider = qq, editable = true)
        val mine = candidate(7, provider = netease, editable = false)
        val state = resolve(recorded = 7, candidates = listOf(other, mine))
        assertEquals(netease, state.destination?.provider)
        assertNull(state.removable)
    }

    @Test fun oldQueueInfersPlaylistFromSubstantialOverlap() {
        val mine = candidate(7, tracks = listOf("a", "b", "c", "d"), editable = true)
        val unrelated = candidate(8, tracks = listOf("a", "x", "y", "z"), editable = true)
        val state = resolve(candidates = listOf(unrelated, mine))
        assertEquals(7L, state.destination?.id)
        assertEquals(7L, state.removable?.id)
    }

    @Test fun inferredCollectedPlaylistIsNotRemovable() {
        val collected = candidate(7, tracks = listOf("a", "b", "c"), editable = false)
        val state = resolve(candidates = listOf(collected))
        assertEquals(7L, state.destination?.id)
        assertNull(state.removable)
    }

    @Test fun singleSongQueueInfersOnlyUniqueHolder() {
        val mine = candidate(7, tracks = listOf("a", "b"), editable = true)
        assertEquals(7L, resolve(queue = listOf("a"), candidates = listOf(mine)).destination?.id)
        val other = candidate(8, tracks = listOf("a", "c"), editable = true)
        val ambiguous = resolve(queue = listOf("a"), candidates = listOf(mine, other))
        assertTrue(ambiguous.recents)
        assertNull(ambiguous.removable)
    }

    @Test fun unloadedPlaylistsDoNotInfer() {
        val unknown = candidate(7, tracks = null, editable = true)
        val state = resolve(candidates = listOf(unknown))
        assertTrue(state.recents)
        assertNull(state.removable)
    }

    @Test fun recentsFallbackOffersDeleteOnlyForUniqueEditableHolder() {
        val mine = candidate(7, tracks = listOf("a", "x", "y", "z", "w"), editable = true)
        val state = resolve(candidates = listOf(mine))
        assertTrue(state.recents)
        assertEquals(7L, state.removable?.id)
        val another = candidate(8, tracks = listOf("a", "p", "q", "r", "s"), editable = true)
        assertNull(resolve(candidates = listOf(mine, another)).removable)
    }

    @Test fun likedListIsNeverRemovable() {
        // canEditPlaylist already excludes liked lists, so editable=false here.
        val liked = candidate(7, tracks = listOf("a", "b", "c"), editable = false, liked = true)
        val state = resolve(recorded = 7, candidates = listOf(liked))
        assertEquals(7L, state.destination?.id)
        assertNull(state.removable)
    }

    @Test fun noSourceAtAllFallsBackToRecents() {
        val state = resolve(queue = emptyList())
        assertTrue(state.recents)
        assertNull(state.destination)
        assertNull(state.removable)
    }
}
