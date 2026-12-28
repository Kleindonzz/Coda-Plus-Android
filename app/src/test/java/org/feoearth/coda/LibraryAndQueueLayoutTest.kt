// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryAndQueueLayoutTest {
    @Test fun searchSharesExtraSpaceButNeverShrinksLabelsOrTargets() {
        assertEquals(listOf(80, 80, 80), searchScopeWidths(listOf(48, 64, 48), 240))
        assertEquals(listOf(60, 120, 60), searchScopeWidths(listOf(48, 120, 48), 240))
        for (count in 1..24) {
            val minimums = List(count) { 48 + 13 * (it % 4) }
            for (width in 1..1200 step 13) {
                val tabs = searchScopeWidths(minimums, width)
                assertEquals(maxOf(width, minimums.sum()), tabs.sum())
                tabs.indices.forEach { assertTrue(tabs[it] >= minimums[it]) }
            }
        }
    }

    @Test fun selectedPlatformScrollsOnlyAsFarAsNeeded() {
        assertEquals(0, searchScopeScroll(0, 48, 220, 312))
        assertEquals(64, searchScopeScroll(80, 128, 220, 64))
        assertEquals(180, searchScopeScroll(320, 80, 220, 0))
        assertEquals(320, searchScopeScroll(320, 400, 220, 0))
    }

    @Test fun shortcutCaptionsYieldToFullSizeIconsWhenSpaceIsTight() {
        assertFalse(fitsLibraryShortcutLabels(280f, 1f))
        assertTrue(fitsLibraryShortcutLabels(320f, 1f))
        assertFalse(fitsLibraryShortcutLabels(320f, 2f))
        assertTrue(fitsLibraryShortcutLabels(400f, 2f))
    }

}
