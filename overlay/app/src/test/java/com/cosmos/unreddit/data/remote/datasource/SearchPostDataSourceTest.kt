package com.cosmos.unreddit.data.remote.datasource

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchPostDataSourceTest {

    @Test
    fun `supplements only when NSFW is enabled on the first page`() {
        assertTrue(SearchPostDataSource.shouldSupplementNsfw(includeNsfw = true, after = null))
        assertFalse(SearchPostDataSource.shouldSupplementNsfw(includeNsfw = false, after = null))
        assertFalse(SearchPostDataSource.shouldSupplementNsfw(includeNsfw = true, after = "t3_cursor"))
    }

    @Test
    fun `supplemental ids skip existing and duplicate posts and respect cap`() {
        val actual = SearchPostDataSource.uniqueSupplementalPostIds(
            existingIds = setOf("t3_existing"),
            candidateIds = listOf(
                "t3_existing",
                "t3_one",
                "t3_one",
                "t3_two",
                "t3_three",
            ),
            limit = 2,
        )

        assertEquals(listOf("t3_one", "t3_two"), actual)
    }

    @Test
    fun `zero cap produces no supplemental posts`() {
        assertTrue(
            SearchPostDataSource.uniqueSupplementalPostIds(
                existingIds = emptySet(),
                candidateIds = listOf("t3_one"),
                limit = 0,
            ).isEmpty(),
        )
    }
}
