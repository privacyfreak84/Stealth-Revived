package com.cosmos.unreddit.ui.common.compose

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Retains lazy-list state while Navigation Compose removes an inactive destination's composition.
 *
 * LazyListState is deliberately held outside the destination composition. Each screen supplies a
 * stable route/content key, so returning from a post or media viewer reattaches the same state
 * object instead of constructing a list at item zero.
 */
internal class PersistentListStateRegistry(
    private val maxEntries: Int = 100,
) {
    private val states = LinkedHashMap<String, LazyListState>(16, 0.75f, true)

    init {
        require(maxEntries > 0)
    }

    @Synchronized
    fun get(key: String): LazyListState {
        require(key.isNotBlank())
        return states[key] ?: LazyListState().also { state ->
            states[key] = state
            if (states.size > maxEntries) {
                val eldestKey = states.entries.iterator().next().key
                states.remove(eldestKey)
            }
        }
    }
}

private val persistentListStateRegistry = PersistentListStateRegistry()

/** Returns the same scroll state for [key] across navigation away from and back to a screen. */
@Composable
fun rememberPersistentLazyListState(key: String): LazyListState =
    remember(key) { persistentListStateRegistry.get(key) }
