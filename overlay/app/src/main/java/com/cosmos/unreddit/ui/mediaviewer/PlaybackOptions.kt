package com.cosmos.unreddit.ui.mediaviewer

import java.util.Locale

internal val supportedPlaybackSpeeds = listOf(
    0.25f,
    0.5f,
    0.75f,
    1f,
    1.25f,
    1.5f,
    1.75f,
    2f,
)

internal val supportedSeekIntervals = listOf(5, 10, 15, 30)

internal fun formatPlaybackSpeed(speed: Float): String {
    val formatted = String.format(Locale.US, "%.2f", speed)
        .trimEnd('0')
        .trimEnd('.')
    return "${formatted}×"
}
