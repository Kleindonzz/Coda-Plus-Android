package com.kleindonzz.codaplus

import com.kleindonzz.codaplus.data.Catalog
import com.kleindonzz.codaplus.data.QueueLogic
import com.kleindonzz.codaplus.data.SearchHistoryLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {
    @Test
    fun searchHistory_latestFirst_dedupeCaseInsensitive() {
        var h = SearchHistoryLogic.record(emptyList(), "First Love")
        h = SearchHistoryLogic.record(h, "周杰伦")
        h = SearchHistoryLogic.record(h, "first love")
        assertEquals(listOf("first love", "周杰伦"), h)
    }

    @Test
    fun searchHistory_cappedAt20_blankIgnored() {
        var h = emptyList<String>()
        repeat(25) { h = SearchHistoryLogic.record(h, "term$it") }
        assertEquals(20, h.size)
        assertEquals("term24", h.first())
        assertEquals(h, SearchHistoryLogic.record(h, "  "))
    }

    @Test
    fun searchHistory_sanitizeDirtyData() {
        val h = SearchHistoryLogic.sanitize(listOf(" a ", "", "A", "b"))
        assertEquals(listOf("a", "b"), h)
    }

    @Test
    fun queueSections_historyCurrentUpcoming() {
        val s = QueueLogic.sections(listOf(1, 2, 3, 4), 1)
        assertEquals(listOf(1), s.history)
        assertEquals(2, s.current)
        assertEquals(listOf(3, 4), s.upcoming)
        val empty = QueueLogic.sections(emptyList<Int>(), -1)
        assertNull(empty.current)
        assertTrue(empty.upcoming.isEmpty())
    }

    @Test
    fun catalogSearch_matchesTitleArtistAlbum() {
        assertTrue(Catalog.search("soundhelix").isNotEmpty())
        assertTrue(Catalog.search("SCHÜRGER").isNotEmpty())
        assertTrue(Catalog.search("不存在的歌xyz").isEmpty())
        assertTrue(Catalog.search("  ").isEmpty())
    }
}
