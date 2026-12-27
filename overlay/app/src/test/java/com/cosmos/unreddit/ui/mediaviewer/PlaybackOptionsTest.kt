package com.cosmos.unreddit.ui.mediaviewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackOptionsTest {

    @Test
    fun includesUsefulPlaybackSpeedPresets() {
        assertEquals(
            listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f),
            supportedPlaybackSpeeds,
        )
    }

    @Test
    fun formatsPlaybackSpeedWithoutUnnecessaryZeroes() {
        assertEquals("0.25×", formatPlaybackSpeed(0.25f))
        assertEquals("0.5×", formatPlaybackSpeed(0.5f))
        assertEquals("1×", formatPlaybackSpeed(1f))
        assertEquals("1.25×", formatPlaybackSpeed(1.25f))
        assertEquals("2×", formatPlaybackSpeed(2f))
    }

    @Test
    fun hasConfigurableDoubleTapSeekIntervals() {
        assertTrue(supportedSeekIntervals.contains(5))
        assertTrue(supportedSeekIntervals.contains(10))
        assertTrue(supportedSeekIntervals.contains(15))
        assertTrue(supportedSeekIntervals.contains(30))
    }
}
