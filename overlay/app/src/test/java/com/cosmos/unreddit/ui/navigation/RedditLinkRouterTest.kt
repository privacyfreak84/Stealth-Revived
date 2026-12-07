package com.cosmos.unreddit.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RedditLinkRouterTest {
    @Test
    fun extractsPostUrlFromBrowserShareText() {
        val url = "https://www.reddit.com/r/android/comments/abc123/example_post/"

        assertEquals(url, RedditLinkRouter.extractRedditLink("Check this out: $url."))
    }

    @Test
    fun extractsRedditShortLink() {
        val url = "https://redd.it/abc123"

        assertEquals(url, RedditLinkRouter.extractRedditLink("$url\nShared from browser"))
    }

    @Test
    fun recognizesBareRedditHost() {
        val url = "www.reddit.com/r/android/comments/abc123/example_post/"

        assertEquals(url, RedditLinkRouter.extractRedditLink(url))
    }

    @Test
    fun ignoresNonRedditLinks() {
        assertNull(RedditLinkRouter.extractRedditLink("https://example.com/posts/abc123"))
    }
}
