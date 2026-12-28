// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TweakFeaturesTest {
    @Test fun autoPlayModes() {
        assertFalse(shouldAutoPlay(AutoPlayMode.Off, true, hasTrack = true, playing = false))
        assertTrue(shouldAutoPlay(AutoPlayMode.FirstEnter, true, hasTrack = true, playing = false))
        assertFalse(shouldAutoPlay(AutoPlayMode.FirstEnter, false, hasTrack = true, playing = false))
        assertTrue(shouldAutoPlay(AutoPlayMode.EveryOpen, false, hasTrack = true, playing = false))
        assertFalse(shouldAutoPlay(AutoPlayMode.EveryOpen, false, hasTrack = false, playing = false))
        assertFalse(shouldAutoPlay(AutoPlayMode.EveryOpen, false, hasTrack = true, playing = true))
        assertEquals(AutoPlayMode.Off, AutoPlayMode.fromStored(null))
        assertEquals(AutoPlayMode.EveryOpen, AutoPlayMode.fromStored("EveryOpen"))
    }

    @Test fun currentLyricLine() {
        val lines = listOf(
            LyricLine(0, "第一行"), LyricLine(5000, "第二行"), LyricLine(9000, "  "), LyricLine(12000, "第三行"),
        )
        assertNull(currentLyricText(emptyList(), 1000))
        assertEquals("第一行", currentLyricText(lines, 4999))
        assertEquals("第二行", currentLyricText(lines, 5000))
        assertEquals("第二行", currentLyricText(lines, 10000))
        assertEquals("第三行", currentLyricText(lines, 99999))
    }
}
