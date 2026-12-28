// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueHistoryTest {
    private fun entry(id: String, source: Long = 0, playedAt: Long = 0) =
        QueueHistoryEntry(Track(id, "歌曲$id", "歌手"), source, playedAt)

    @Test fun replayFromSamePlaylistMovesRowToFront() {
        val entries = listOf(entry("b", 2), entry("a", 1), entry("c", 3))
        val updated = insertQueueHistory(entries, entry("a", 1, playedAt = 9))
        assertEquals(listOf("a", "b", "c"), updated.map { it.track.id })
        assertEquals(9L, updated.first().playedAt)
    }

    @Test fun sameSongFromDifferentPlaylistsKeepsSeparateRows() {
        val entries = listOf(entry("a", 1))
        val updated = insertQueueHistory(entries, entry("a", 2))
        assertEquals(listOf(2L, 1L), updated.map { it.source })
    }

    @Test fun insertCapsAtLimit() {
        var entries = emptyList<QueueHistoryEntry>()
        for (index in 0 until QUEUE_HISTORY_LIMIT + 5) {
            entries = insertQueueHistory(entries, entry("t$index"))
        }
        assertEquals(QUEUE_HISTORY_LIMIT, entries.size)
        assertEquals("t${QUEUE_HISTORY_LIMIT + 4}", entries.first().track.id)
    }

    @Test fun displayIsOldestFirstWithoutCurrentSongsLatestEntry() {
        // Newest first: current c, then b, a. Display above c: a, b.
        val entries = listOf(entry("c", 1), entry("b", 1), entry("a", 2))
        assertEquals(listOf("a", "b"), queueHistoryDisplay(entries, "c").map { it.track.id })
        // Current song not recorded yet: nothing is dropped.
        assertEquals(listOf("a", "b", "c"), queueHistoryDisplay(entries, "z").map { it.track.id })
        // The same song from an older playlist stays in history.
        val repeated = listOf(entry("c", 1), entry("b", 1), entry("c", 2))
        assertEquals(listOf("c", "b"), queueHistoryDisplay(repeated, "c").map { it.track.id })
        assertEquals(listOf(2L, 1L), queueHistoryDisplay(repeated, "c").map { it.source })
    }

    @Test fun displayCapsAtLimitKeepingMostRecent() {
        val entries = (0 until 150).map { entry("t$it") } // t0 newest
        val display = queueHistoryDisplay(entries, "current")
        assertEquals(QUEUE_HISTORY_DISPLAY_LIMIT, display.size)
        assertEquals("t99", display.first().track.id)
        assertEquals("t0", display.last().track.id)
    }

    @Test fun previousWalksBackAcrossPlaylistsWithoutPingPong() {
        val walk = QueueHistoryWalk()
        // Played a (playlist 1), b (playlist 1), then c (playlist 2).
        var entries = listOf(entry("c", 2), entry("b", 1), entry("a", 1))
        assertEquals(entry("b", 1), (walk.next("c", entries) as PreviousStep.Entry).entry)
        // Playing b re-records it at the head; the walk must continue to a,
        // not bounce back to c.
        entries = insertQueueHistory(entries, entry("b", 1, playedAt = 5))
        assertEquals(entry("a", 1), (walk.next("b", entries) as PreviousStep.Entry).entry)
        entries = insertQueueHistory(entries, entry("a", 1, playedAt = 6))
        // Exhausted: queue fallback without the repeat-all wrap.
        assertEquals(PreviousStep.QueueFallback(wrap = false), walk.next("a", entries))
    }

    @Test fun previousWithNoHistoryFallsBackWithWrap() {
        val walk = QueueHistoryWalk()
        assertEquals(PreviousStep.QueueFallback(wrap = true), walk.next("c", emptyList()))
        // Only the current song recorded: same fallback.
        assertEquals(
            PreviousStep.QueueFallback(wrap = true),
            walk.next("c", listOf(entry("c", 1))),
        )
    }

    @Test fun previousSkipsSameSongFromAnotherPlaylist() {
        val walk = QueueHistoryWalk()
        val entries = listOf(entry("c", 2), entry("c", 1), entry("b", 1))
        // Fresh walk drops both c entries at the head.
        assertEquals(entry("b", 1), (walk.next("c", entries) as PreviousStep.Entry).entry)
    }

    @Test fun rapidPreviousPressesKeepWalkingBeforeLanding() {
        val walk = QueueHistoryWalk()
        val entries = listOf(entry("d", 2), entry("c", 1), entry("b", 1), entry("a", 1))
        assertEquals(entry("c", 1), (walk.next("d", entries) as PreviousStep.Entry).entry)
        // Current is still d while c resolves; the next press goes to b.
        assertEquals(entry("b", 1), (walk.next("d", entries) as PreviousStep.Entry).entry)
        assertEquals(entry("a", 1), (walk.next("b", entries) as PreviousStep.Entry).entry)
    }

    @Test fun tappingHistoryRowStartsWalkFromOlderEntries() {
        val walk = QueueHistoryWalk()
        val entries = listOf(entry("d", 2), entry("c", 1), entry("b", 1), entry("a", 1))
        walk.startAt(entry("b", 1), entries)
        assertEquals(entry("a", 1), (walk.next("b", entries) as PreviousStep.Entry).entry)
        assertEquals(PreviousStep.QueueFallback(wrap = false), walk.next("a", entries))
    }

    @Test fun resetEndsWalk() {
        val walk = QueueHistoryWalk()
        val entries = listOf(entry("c", 2), entry("b", 1), entry("a", 1))
        walk.next("c", entries)
        walk.reset()
        // Fresh walk from b's head position goes back to c, the newest other.
        val reordered = insertQueueHistory(entries, entry("b", 1, playedAt = 5))
        assertEquals(entry("c", 2), (walk.next("b", reordered) as PreviousStep.Entry).entry)
    }

    @Test fun encodeDecodeRoundTripsAndDeduplicates() {
        val entries = listOf(entry("b", 2, 20), entry("a", 1, 10), entry("b", 2, 5))
        val decoded = decodeQueueHistory(encodeQueueHistory(entries))
        assertEquals(listOf(entry("b", 2, 20), entry("a", 1, 10)), decoded)
        assertTrue(decodeQueueHistory(null).isEmpty())
        assertTrue(decodeQueueHistory("not json").isEmpty())
        assertTrue(decodeQueueHistory("[]").isEmpty())
    }

    @Test fun seedFromPlainHistoryHasNoSource() {
        val raw = org.json.JSONArray()
            .put(entry("b").track.toJson()).put(entry("a").track.toJson()).toString()
        val seeded = seedQueueHistory(raw)
        assertEquals(listOf("b", "a"), seeded.map { it.track.id })
        assertTrue(seeded.all { it.source == 0L })
        assertTrue(seedQueueHistory(null).isEmpty())
        assertTrue(seedQueueHistory("junk").isEmpty())
    }

    @Test fun currentLabelIndexAnchorsBelowHistory() {
        assertEquals(0, queueCurrentLabelIndex(historyCount = 0, hasCurrent = true))
        assertEquals(4, queueCurrentLabelIndex(historyCount = 3, hasCurrent = true))
        assertEquals(0, queueCurrentLabelIndex(historyCount = 3, hasCurrent = false))
        // history label + 3 rows + current label + current row + upcoming label
        assertEquals(7, queueUpcomingStartIndex(historyCount = 3, hasCurrent = true))
        assertEquals(3, queueUpcomingStartIndex(historyCount = 0, hasCurrent = true))
        assertEquals(1, queueUpcomingStartIndex(historyCount = 0, hasCurrent = false))
    }
}
