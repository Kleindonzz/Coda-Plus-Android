// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarStyleTest {
    @Test fun storedValueFallsBackToOriginal() {
        assertEquals(BottomBarStyle.Original, BottomBarStyle.fromStored(null))
        assertEquals(BottomBarStyle.Original, BottomBarStyle.fromStored("bogus"))
        assertEquals(BottomBarStyle.Shrinking, BottomBarStyle.fromStored("Shrinking"))
        assertEquals(BottomBarStyle.Safari, BottomBarStyle.fromStored("Safari"))
    }

    @Test fun shrinkAfterScrollingDownPastThreshold() {
        val logic = DockShrinkLogic(threshold = 90f)
        assertFalse(logic.onScroll(-40f))
        assertFalse(logic.onScroll(-40f))
        assertTrue(logic.onScroll(-40f))
    }

    @Test fun expandAfterScrollingUpPastThreshold() {
        val logic = DockShrinkLogic(threshold = 90f)
        logic.onScroll(-200f)
        assertTrue(logic.shrunk)
        assertTrue(logic.onScroll(40f))
        assertFalse(logic.onScroll(60f))
    }

    @Test fun directionReversalResetsAccumulation() {
        val logic = DockShrinkLogic(threshold = 90f)
        logic.onScroll(-80f)
        logic.onScroll(10f)
        assertFalse(logic.onScroll(-80f))
    }

    @Test fun expandResets() {
        val logic = DockShrinkLogic(threshold = 90f)
        logic.onScroll(-200f)
        logic.expand()
        assertFalse(logic.shrunk)
        assertFalse(logic.onScroll(-10f))
    }
}
