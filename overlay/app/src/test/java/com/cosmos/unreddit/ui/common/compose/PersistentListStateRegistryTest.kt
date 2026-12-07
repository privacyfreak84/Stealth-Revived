package com.cosmos.unreddit.ui.common.compose

import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class PersistentListStateRegistryTest {

    @Test
    fun sameScreenKeyReusesItsListState() {
        val registry = PersistentListStateRegistry()

        val first = registry.get("home:posts")
        val returned = registry.get("home:posts")

        assertSame(first, returned)
    }

    @Test
    fun differentScreenKeysKeepIndependentListStates() {
        val registry = PersistentListStateRegistry()

        val home = registry.get("home:posts")
        val subreddit = registry.get("subreddit:android")

        assertNotSame(home, subreddit)
    }

    @Test
    fun leastRecentlyUsedStateIsEvictedWhenRegistryIsFull() {
        val registry = PersistentListStateRegistry(maxEntries = 2)

        val first = registry.get("first")
        val second = registry.get("second")
        registry.get("first")
        registry.get("third")

        assertSame(first, registry.get("first"))
        assertNotSame(second, registry.get("second"))
    }
}
