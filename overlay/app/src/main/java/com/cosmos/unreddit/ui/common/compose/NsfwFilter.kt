package com.cosmos.unreddit.ui.common.compose

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.cosmos.unreddit.R

/**
 * Per-screen filter for mature content. It only matters when "Show NSFW content" is on;
 * with it off, NSFW posts are already removed before they reach the screen.
 */
enum class NsfwFilter(@StringRes val label: Int, @StringRes val shortLabel: Int?) {
    ALL(R.string.nsfw_filter_all, null),
    HIDE(R.string.nsfw_filter_hide, R.string.nsfw_filter_hide_short),
    ONLY(R.string.nsfw_filter_only, R.string.nsfw_filter_only_short);

    fun allows(isNsfw: Boolean): Boolean = when (this) {
        ALL -> true
        HIDE -> !isNsfw
        ONLY -> isNsfw
    }
}

/** Whether "Show NSFW content" is on, provided once at the app root. */
val LocalShowNsfw = compositionLocalOf { false }

/** A filter that survives navigation and rotation; resets to [NsfwFilter.ALL] per screen. */
@Composable
fun rememberNsfwFilter(): MutableState<NsfwFilter> = rememberSaveable { mutableStateOf(NsfwFilter.ALL) }

/** Short text for a screen subtitle, such as "NSFW only"; null when nothing is filtered. */
@Composable
fun NsfwFilter.subtitleSuffix(): String? = shortLabel?.let { stringResource(it) }
