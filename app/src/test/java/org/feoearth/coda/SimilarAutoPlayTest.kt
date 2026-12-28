// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimilarAutoPlayTest {
    private fun eligible(
        enabled: Boolean = true, playWhenReady: Boolean = true, hasNext: Boolean = false,
        repeat: QueueRepeat = QueueRepeat.Off, radio: Boolean = false,
        listeningFeed: Boolean = false, offline: Boolean = false,
        online: Boolean = true, supported: Boolean = true,
    ) = similarRefillEligible(
        SimilarRefillContext(enabled, playWhenReady, hasNext, repeat, radio, listeningFeed, offline, online, supported),
    )

    @Test
    fun tailOfNormalQueueIsEligible() {
        assertTrue(eligible())
    }

    @Test
    fun exclusionsBlockRefill() {
        assertFalse(eligible(enabled = false))
        assertFalse(eligible(playWhenReady = false))
        assertFalse(eligible(hasNext = true))
        assertFalse(eligible(repeat = QueueRepeat.One))
        assertFalse(eligible(repeat = QueueRepeat.All))
        assertFalse(eligible(radio = true))
        assertFalse(eligible(listeningFeed = true))
        assertFalse(eligible(offline = true))
        assertFalse(eligible(online = false))
        assertFalse(eligible(supported = false))
    }

    private fun track(id: String) = Track(id, "title-$id", "artist")

    @Test
    fun batchExcludesSeedQueuedAndDuplicatesAndCapsAt20() {
        val fetched = listOf(track("seed"), track("queued"), track("a"), track("a")) +
            (0 until 30).map { track("s$it") }
        val batch = similarRefillBatch(fetched, setOf("queued", "seed"), "seed")
        assertEquals(20, batch.size)
        assertEquals("a", batch.first().id)
        assertEquals(batch.map { it.id }.distinct(), batch.map { it.id })
        assertFalse(batch.any { it.id == "seed" || it.id == "queued" })
    }

    @Test
    fun batchIsEmptyWhenNothingNew() {
        assertTrue(similarRefillBatch(listOf(track("seed")), setOf("seed"), "seed").isEmpty())
        assertTrue(similarRefillBatch(emptyList(), emptySet(), "seed").isEmpty())
    }

    @Test
    fun attemptsCapPerSlotAndResetOnNewSlot() {
        val attempts = SimilarRefillAttempts()
        assertTrue(attempts.tryAcquire("slot-1"))
        assertTrue(attempts.tryAcquire("slot-1"))
        assertFalse(attempts.tryAcquire("slot-1"))
        assertTrue(attempts.tryAcquire("slot-2"))
        attempts.reset()
        assertTrue(attempts.tryAcquire("slot-2"))
    }
}
