package com.cosmos.unreddit.data.remote.datasource

import com.cosmos.unreddit.data.model.Sorting
import com.cosmos.unreddit.data.remote.api.reddit.model.AboutChild
import com.cosmos.unreddit.data.remote.api.reddit.model.Listing
import com.cosmos.unreddit.data.remote.api.reddit.model.ListingData
import com.cosmos.unreddit.data.remote.api.reddit.model.PostChild
import com.cosmos.unreddit.data.remote.api.reddit.source.CurrentSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Reddit's anonymous SearchPosts operation suppresses mature posts even when the request
 * carries the NSFW filter. REST search is blocked for this OAuth client, so recover the
 * missing NSFW results from the feeds of matching NSFW communities.
 *
 * The supplement is deliberately limited to the first page. The regular search cursor
 * remains authoritative for subsequent pages and is never mixed with community-feed cursors.
 */
class SearchPostDataSource(
    private val source: CurrentSource,
    query: String,
    sorting: Sorting,
    private val includeNsfw: Boolean = false,
) : PostListDataSource(source, query, sorting) {

    override suspend fun getResponse(query: String, sorting: Sorting, after: String?): Listing {
        val posts = source.searchPost(query, sorting.generalSorting, sorting.timeSorting, after)
        if (!shouldSupplementNsfw(includeNsfw, after)) return posts

        val additionalNsfwPosts = fetchNsfwPosts(query, sorting)
        if (additionalNsfwPosts.isEmpty()) return posts

        val existingIds = posts.data.children
            .filterIsInstance<PostChild>()
            .mapTo(HashSet()) { it.data.name }

        val acceptedIds = uniqueSupplementalPostIds(
            existingIds,
            additionalNsfwPosts.map { it.data.name },
            MAX_NSFW_POSTS,
        ).toMutableSet()
        if (acceptedIds.isEmpty()) return posts

        val mergedChildren = posts.data.children + additionalNsfwPosts.filter { post ->
            acceptedIds.remove(post.data.name)
        }

        return Listing(
            posts.kind,
            ListingData(
                posts.data.modhash,
                mergedChildren.size,
                mergedChildren,
                posts.data.after,
                posts.data.before,
            ),
        )
    }

    private suspend fun fetchNsfwPosts(query: String, sorting: Sorting): List<PostChild> =
        try {
            val matchingSubreddits = source.searchSubreddit(query, null, null).data.children
                .mapNotNull { (it as? AboutChild)?.data }
                .filter { it.over18 == true }
                .map { it.displayName }
                .filter { it.isNotBlank() }
                .distinct()
                .take(MAX_NSFW_SUBREDDITS)

            if (matchingSubreddits.isEmpty()) {
                emptyList()
            } else {
                val postsByCommunity = coroutineScope {
                    matchingSubreddits.map { subreddit ->
                        async {
                            try {
                                source.getSubreddit(
                                    subreddit,
                                    sorting.generalSorting,
                                    sorting.timeSorting,
                                ).data.children
                                    .filterIsInstance<PostChild>()
                                    .distinctBy { it.data.name }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                // One unavailable community must not discard the other feeds.
                                emptyList()
                            }
                        }
                    }.awaitAll()
                }
                interleaveCommunityResults(postsByCommunity, MAX_NSFW_POSTS)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Preserve normal search results if mature-community discovery is unavailable.
            emptyList()
        }

    internal companion object {
        private const val MAX_NSFW_SUBREDDITS = 10
        private const val MAX_NSFW_POSTS = 25

        internal fun shouldSupplementNsfw(includeNsfw: Boolean, after: String?): Boolean =
            includeNsfw && after == null

        /**
         * Mixes each community's feed into the shared result window before a global cap is
         * applied. Flattening feeds first lets the first community consume every available
         * slot (its feed already contains a full page), starving all later communities.
         */
        internal fun <T> interleaveCommunityResults(
            communityResults: List<List<T>>,
            limit: Int,
        ): List<T> {
            if (limit <= 0 || communityResults.isEmpty()) return emptyList()

            val mixed = ArrayList<T>(limit)
            var depth = 0
            while (mixed.size < limit) {
                var foundAtDepth = false
                for (community in communityResults) {
                    val item = community.getOrNull(depth) ?: continue
                    mixed += item
                    foundAtDepth = true
                    if (mixed.size == limit) break
                }
                if (!foundAtDepth) break
                depth++
            }
            return mixed
        }

        internal fun uniqueSupplementalPostIds(
            existingIds: Set<String>,
            candidateIds: Iterable<String>,
            limit: Int,
        ): List<String> {
            if (limit <= 0) return emptyList()
            val seen = existingIds.toMutableSet()
            return candidateIds.asSequence()
                .filter { it.isNotBlank() && seen.add(it) }
                .take(limit)
                .toList()
        }
    }
}
