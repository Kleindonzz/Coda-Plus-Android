// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryTest {
    @Test
    fun newestFirstDedupesCaseInsensitivelyAndCapsAt20() {
        var history = emptyList<String>()
        repeat(25) { history = mergeSearchHistory(history, "song$it") }
        assertEquals(20, history.size)
        assertEquals("song24", history.first())
        history = mergeSearchHistory(history, "SONG24")
        assertEquals("SONG24", history.first())
        assertEquals(20, history.size)
        assertEquals(history, mergeSearchHistory(history, "  "))
    }
}
